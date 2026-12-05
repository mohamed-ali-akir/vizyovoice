package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.Limits
import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.port.outbound.AppLauncherPort
import dev.vizyovoice.domain.port.outbound.FoundVideo
import dev.vizyovoice.domain.port.outbound.MediaPort
import dev.vizyovoice.domain.port.outbound.SearchResult
import dev.vizyovoice.domain.port.outbound.StoragePort
import dev.vizyovoice.domain.port.outbound.TimerPort
import dev.vizyovoice.domain.port.outbound.VideoFinderPort
import dev.vizyovoice.domain.port.outbound.VolumePort
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What actually happened: commands run in order, stopping at the first failure. */
data class ExecutionReport(
    val executed: List<Command>,
    val phrases: List<String>,
    val failure: DomainError? = null,
)

/**
 * Runs already-validated commands in order. One execution at a time (two phones talking at once
 * must not interleave volume reads and writes).
 */
class CommandExecutor(
    private val volume: VolumePort,
    private val launcher: AppLauncherPort,
    private val media: MediaPort,
    private val timer: TimerPort,
    private val storage: StoragePort,
    private val validator: CommandValidator,
    private val finder: VideoFinderPort,
    private val assistant: AssistantActions = AssistantActions.NONE,
) {
    private val mutex = Mutex()

    suspend fun execute(
        commands: List<Command>,
        available: AvailableActions,
    ): ExecutionReport = mutex.withLock { runAll(commands, available) }

    private suspend fun runAll(
        commands: List<Command>,
        available: AvailableActions,
    ): ExecutionReport {
        val executed = mutableListOf<Command>()
        val phrases = mutableListOf<String>()
        for (command in commands) {
            when (val step = runOne(command, available)) {
                is Step.Done -> {
                    executed += command
                    phrases += step.phrase
                }

                is Step.Failed -> {
                    step.partial?.let { phrases += it }
                    return ExecutionReport(executed, phrases, step.error)
                }
            }
        }
        return ExecutionReport(executed, phrases)
    }

    private suspend fun runOne(
        command: Command,
        available: AvailableActions,
    ): Step =
        when (command) {
            is Command.SetVolume -> {
                setVolume(command.level)
            }

            is Command.AdjustVolume -> {
                // Never guess the current level: a wrong guess could turn "louder" into "quieter".
                val current = safely<Int?>(null) { volume.level() }
                if (current == null) {
                    Step.Failed(DomainError.ExecutionFailed("volume"))
                } else {
                    setVolume((current + command.delta).coerceIn(0, MAX_LEVEL))
                }
            }

            is Command.LaunchApp -> {
                done(safely(false) { launcher.launch(command.app) }, "${command.app.label} lancé", command)
            }

            is Command.Search -> {
                search(command)
            }

            is Command.PlayVideo -> {
                playVideo(command)
            }

            is Command.Media -> {
                media(command)
            }

            is Command.SeekTo -> {
                seek(safely(false) { media.seekTo(command.seconds * MILLIS) }, "Lecture à ${clock(command.seconds)}", command)
            }

            is Command.SeekBy -> {
                seek(safely(false) { media.seekBy(command.seconds * MILLIS) }, seekPhrase(command.seconds), command)
            }

            is Command.SleepTimer -> {
                done(safely(false) { timer.schedule(command.minutes) }, "Mise en veille dans ${command.minutes} min", command)
            }

            // Both only put text on screen here; the feedback hub also says an announcement aloud.
            is Command.ShowMessage, is Command.Announce -> {
                Step.Done(command.onScreenText())
            }

            is Command.RunMacro -> {
                runMacro(command, available)
            }

            is Command.DisableDebugging, is Command.OpenDebugging, is Command.Tell, is Command.Ask, is Command.Remind, is Command.Recite,
            is Command.FindVideos, is Command.PickVideo, is Command.BrowseVideos, is Command.Navigate, is Command.ClickText,
            -> {
                delegate(command)
            }
        }

    /** Commands served by the assistant services (security, prayer times...), not by device ports. */
    private suspend fun delegate(command: Command): Step =
        when (val result = safely<Outcome<String>?>(null) { assistant.run(command) }) {
            is Outcome.Success -> Step.Done(result.value)
            is Outcome.Failure -> Step.Failed(result.error)
            null -> Step.Failed(DomainError.ExecutionFailed(command.describe()))
        }

    /**
     * Play and pause go to the assistant services first: "pause" during a recitation ends the recitation, "reprends"
     * closes a full-screen window. Null when none of them answered: the media key then goes to the video.
     */
    private suspend fun assistantFirst(command: Command.Media): Step? =
        if (command.action != MediaAction.PAUSE && command.action != MediaAction.PLAY) {
            null
        } else {
            (safely<Outcome<String>?>(null) { assistant.run(command) } as? Outcome.Success)?.let { Step.Done(it.value) }
        }

    /**
     * "avance" / "recule" without a duration: a fixed step through the player, the media key only as a last resort.
     * "pause" during a recitation ends the recitation instead.
     */
    private suspend fun media(command: Command.Media): Step {
        assistantFirst(command)?.let { return it }
        val step =
            when (command.action) {
                MediaAction.SEEK_FWD -> Limits.DEFAULT_SEEK_SECONDS
                MediaAction.SEEK_BACK -> -Limits.DEFAULT_SEEK_SECONDS
                else -> null
            }
        if (step != null && safely(false) { media.seekBy(step * MILLIS) }) return Step.Done(seekPhrase(step))
        return done(safely(false) { media.send(command.action) }, command.action.phrase(), command)
    }

    private fun seek(
        ok: Boolean,
        phrase: String,
        command: Command,
    ): Step = if (ok) Step.Done(phrase) else Step.Failed(DomainError.ExecutionFailed(command.describe()))

    private suspend fun setVolume(level: Int): Step {
        if (!safely(false) { volume.setLevel(level) }) return Step.Failed(DomainError.ExecutionFailed("volume"))
        // The device rounds to its own steps (15 steps = 6.7 % each): announce what it really applied.
        val applied = safely(level) { volume.level() }
        return Step.Done(if (applied == 0) "Son coupé" else "Volume $applied %")
    }

    private suspend fun search(command: Command.Search): Step {
        val query = command.query.trim()
        if (command.app in YOUTUBE_PLAYERS && !safely(true) { finder.allowsOpenSearch() }) return Step.Failed(DomainError.ChannelsOnly)
        return when (safely(SearchResult.FAILED) { launcher.search(command.app, query) }) {
            SearchResult.SEARCHED -> Step.Done("Recherche « $query » sur ${command.app.label}")
            SearchResult.LAUNCHED_ONLY -> Step.Done("${command.app.label} lancé (recherche non disponible)")
            SearchResult.FAILED -> Step.Failed(DomainError.ExecutionFailed("recherche sur ${command.app.label}"))
        }
    }

    private suspend fun playVideo(command: Command.PlayVideo): Step {
        val query = command.query.trim()
        val video = safely<FoundVideo?>(null) { finder.find(query, command.latestFromChannel) }
        if (video != null && safely(false) { launcher.playVideo(KnownApp.YOUTUBE, video.id) }) {
            return Step.Done("Lecture : ${video.title.trim().take(MAX_TITLE_LENGTH)}")
        }
        // Kid mode: YouTube's search page would show every channel.
        if (!safely(true) { finder.allowsOpenSearch() }) {
            return Step.Failed(
                if (video ==
                    null
                ) {
                    DomainError.ChannelsOnly
                } else {
                    DomainError.ExecutionFailed(command.describe())
                },
            )
        }
        // Nothing found, or the video would not open: the search page still beats doing nothing.
        return when (safely(SearchResult.FAILED) { launcher.search(KnownApp.YOUTUBE, query) }) {
            SearchResult.SEARCHED -> Step.Done("Vidéo introuvable, recherche « $query » ouverte")
            SearchResult.LAUNCHED_ONLY -> Step.Done("YouTube lancé (vidéo introuvable)")
            SearchResult.FAILED -> Step.Failed(DomainError.ExecutionFailed(command.describe()))
        }
    }

    private suspend fun runMacro(
        command: Command.RunMacro,
        available: AvailableActions,
    ): Step {
        val name = Macro.normalizeName(command.name)
        val macro =
            safely(emptyList()) { storage.macros() }.firstOrNull { it.name == name }
                ?: return Step.Failed(DomainError.UnknownMacro(command.name))
        // Apps may have been uninstalled since the macro was saved: validate again before running.
        val check = validator.validateMacro(macro, available)
        if (check is Outcome.Failure) return Step.Failed(check.error)
        val report = runAll(macro.commands, available)
        val summary = "Macro « ${macro.name} » : ${report.phrases.joinToString(", ")}"
        return when {
            report.failure == null -> Step.Done(summary)
            report.phrases.isEmpty() -> Step.Failed(report.failure)
            else -> Step.Failed(report.failure, partial = summary)
        }
    }

    private fun done(
        ok: Boolean,
        phrase: String,
        command: Command,
    ): Step = done(ok, phrase, command.describe())

    private fun done(
        ok: Boolean,
        phrase: String,
        action: String,
    ): Step = if (ok) Step.Done(phrase) else Step.Failed(DomainError.ExecutionFailed(action))

    private sealed interface Step {
        data class Done(
            val phrase: String,
        ) : Step

        /** [partial] describes what a macro did before failing. */
        data class Failed(
            val error: DomainError,
            val partial: String? = null,
        ) : Step
    }

    private companion object {
        val YOUTUBE_PLAYERS = setOf(KnownApp.YOUTUBE, KnownApp.SMARTTUBE)

        const val MAX_LEVEL = 100
        const val MAX_TITLE_LENGTH = 80
        const val MILLIS = 1000L
    }
}

internal fun MediaAction.phrase(): String =
    when (this) {
        MediaAction.PLAY -> "Lecture"
        MediaAction.PAUSE -> "Pause"
        MediaAction.SEEK_FWD -> "Avance rapide"
        MediaAction.SEEK_BACK -> "Retour en arrière"
    }

private fun Command.onScreenText(): String =
    when (this) {
        is Command.ShowMessage -> text.trim()
        is Command.Announce -> text.trim()
        else -> ""
    }

internal fun Command.describe(): String =
    when (this) {
        is Command.SetVolume, is Command.AdjustVolume -> "volume"
        is Command.LaunchApp -> "lancement de ${app.label}"
        is Command.Search -> "recherche sur ${app.label}"
        is Command.PlayVideo -> "lecture d'une vidéo YouTube"
        is Command.Media -> action.phrase().lowercase()
        is Command.SleepTimer -> "minuteur de veille"
        is Command.ShowMessage -> "message"
        is Command.Announce -> "annonce"
        is Command.RunMacro -> "macro « $name »"
        is Command.SeekTo, is Command.SeekBy -> "déplacement dans la vidéo (aucune vidéo en lecture ?)"
        is Command.DisableDebugging -> "coupure du débogage ADB"
        is Command.OpenDebugging -> "ouverture du débogage ADB"
        is Command.Tell -> "réponse"
        is Command.Ask -> "réponse à la question"
        is Command.Remind -> "rappel"
        is Command.Recite -> "récitation"
        is Command.FindVideos -> "recherche de vidéos"
        is Command.PickVideo -> "vidéo $number"
        is Command.BrowseVideos -> "liste de vidéos"
        is Command.Navigate -> key.label.lowercase()
        is Command.ClickText -> "clic sur « $text »"
    }

private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3600

/** 600 → "10:00", 4830 → "1:20:30". */
internal fun clock(seconds: Int): String {
    val h = seconds / SECONDS_PER_HOUR
    val m = seconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val s = seconds % SECONDS_PER_MINUTE
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** 120 → "Avance de 2 min", -30 → "Retour de 30 s", 90 → "Avance de 1 min 30 s". */
internal fun seekPhrase(seconds: Int): String {
    val amount = kotlin.math.abs(seconds)
    val parts =
        listOfNotNull(
            (amount / SECONDS_PER_HOUR).takeIf { it > 0 }?.let { "$it h" },
            (amount % SECONDS_PER_HOUR / SECONDS_PER_MINUTE).takeIf { it > 0 }?.let { "$it min" },
            (amount % SECONDS_PER_MINUTE).takeIf { it > 0 }?.let { "$it s" },
        )
    return (if (seconds > 0) "Avance de " else "Retour de ") + parts.joinToString(" ")
}
