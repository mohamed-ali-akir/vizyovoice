package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.InfoTopic
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.Limits
import dev.vizyovoice.domain.model.Macro

/** Sole judge of what may run. Any invalid command rejects the whole utterance. */
class CommandValidator {
    /**
     * @param macros stored macros: the content of every macro the utterance runs is validated too, so that an
     * invalid macro rejects the whole sentence before anything runs.
     * @param direct true for a command sent by a phone button (`/v1/commands`), false for an interpreted sentence.
     */
    fun validateUtterance(
        commands: List<Command>,
        available: AvailableActions,
        macros: Collection<Macro> = emptyList(),
        direct: Boolean = false,
    ): Outcome<List<Command>> {
        if (commands.isEmpty()) return Outcome.Failure(DomainError.NotUnderstood)
        if (commands.size > Limits.MAX_COMMANDS_PER_UTTERANCE) {
            return Outcome.Failure(DomainError.TooManyCommands(commands.size))
        }
        if (!direct && commands.any { it is Command.OpenDebugging }) return Outcome.Failure(DomainError.DirectCommandOnly)
        val checked = validateAll(commands, available)
        return if (checked is Outcome.Failure) checked else macroContentError(commands, available, macros) ?: checked
    }

    private fun macroContentError(
        commands: List<Command>,
        available: AvailableActions,
        macros: Collection<Macro>,
    ): Outcome.Failure? =
        commands
            .filterIsInstance<Command.RunMacro>()
            .mapNotNull { run -> macros.firstOrNull { it.name == Macro.normalizeName(run.name) } }
            .firstNotNullOfOrNull { validateMacro(it, available) as? Outcome.Failure }

    fun validateMacro(
        macro: Macro,
        available: AvailableActions,
    ): Outcome<Macro> {
        val name = Macro.normalizeName(macro.name)
        return when {
            name.isEmpty() || name.length > Limits.MAX_MACRO_NAME_LENGTH -> {
                Outcome.Failure(DomainError.MacroNameInvalid)
            }

            macro.commands.isEmpty() || macro.commands.size > Limits.MAX_COMMANDS_PER_MACRO -> {
                Outcome.Failure(DomainError.MacroSizeInvalid(macro.commands.size))
            }

            macro.commands.any { it is Command.RunMacro } -> {
                Outcome.Failure(DomainError.NestedMacro)
            }

            macro.commands.any { it is Command.OpenDebugging } -> {
                Outcome.Failure(DomainError.DirectCommandOnly)
            }

            // A question is asked by voice, with its answer now: a stored one would answer an old question.
            macro.commands.any { it is Command.Ask } -> {
                Outcome.Failure(DomainError.DirectCommandOnly)
            }

            macro.commands.any { it is Command.Remind } -> {
                Outcome.Failure(DomainError.ReminderInRoutine)
            }

            else -> {
                when (val checked = validateAll(macro.commands, available)) {
                    is Outcome.Success -> Outcome.Success(Macro(name, checked.value))
                    is Outcome.Failure -> checked
                }
            }
        }
    }

    private fun youTubeQueryError(
        query: String,
        available: AvailableActions,
    ): DomainError? = appError(KnownApp.YOUTUBE, available) ?: queryError(query)

    /** A number of the grid on screen; with no grid, any number is refused. */
    private fun videoNumberError(
        number: Int,
        available: AvailableActions,
    ): DomainError? =
        DomainError.VideoNumberInvalid(number, available.gridVideos).takeUnless { number in 1..maxOf(available.gridVideos, 1) }

    private fun reminderError(command: Command.Remind): DomainError? =
        DomainError
            .RoutineTimeInvalid(command.minuteOfDay)
            .takeUnless { command.minuteOfDay in 0 until Limits.MINUTES_PER_DAY }
            ?: messageError(command.text)

    fun validate(
        command: Command,
        available: AvailableActions,
    ): Outcome<Command> {
        val error: DomainError? =
            rangeError(command) ?: when (command) {
                is Command.LaunchApp -> {
                    appError(command.app, available)
                }

                is Command.Search -> {
                    appError(command.app, available) ?: queryError(command.query)
                }

                is Command.PlayVideo -> {
                    youTubeQueryError(command.query, available)
                }

                is Command.FindVideos -> {
                    youTubeQueryError(command.query, available)
                }

                is Command.PickVideo -> {
                    videoNumberError(command.number, available)
                }

                is Command.ShowMessage, is Command.Announce, is Command.Ask -> {
                    messageError(spokenText(command), textLimit(command))
                }

                is Command.Remind -> {
                    reminderError(command)
                }

                is Command.Navigate, is Command.ClickText -> {
                    navigationError(command)
                }

                is Command.RunMacro -> {
                    DomainError
                        .UnknownMacro(command.name)
                        .takeUnless { Macro.normalizeName(command.name) in available.macroNames }
                }

                else -> {
                    null
                }
            }
        return if (error == null) Outcome.Success(command) else Outcome.Failure(error)
    }

    /** A key pressed 1 to 10 times; a click on a short, non-blank text. */
    private fun navigationError(command: Command): DomainError? =
        when {
            command is Command.Navigate && command.times !in Limits.NAV_REPEAT -> {
                DomainError.NavigationInvalid("Une touche se répète de 1 à ${Limits.NAV_REPEAT.last} fois.")
            }

            command is Command.ClickText && (command.text.isBlank() || command.text.trim().length > Limits.MAX_CLICK_TEXT_LENGTH) -> {
                DomainError.NavigationInvalid("Dites le texte du bouton (${Limits.MAX_CLICK_TEXT_LENGTH} caractères au plus).")
            }

            else -> {
                null
            }
        }

    /** Numeric bounds: volume, sleep timer, position in a video. */
    private fun rangeError(command: Command): DomainError? =
        when (command) {
            is Command.SetVolume -> {
                DomainError.VolumeOutOfRange(command.level).takeUnless { command.level in Limits.VOLUME }
            }

            is Command.AdjustVolume -> {
                DomainError
                    .VolumeDeltaOutOfRange(command.delta)
                    .takeUnless { command.delta != 0 && command.delta in -Limits.MAX_VOLUME_DELTA..Limits.MAX_VOLUME_DELTA }
            }

            is Command.Recite -> {
                DomainError
                    .SurahInvalid(command.surah)
                    .takeUnless { command.surah in 1..Limits.SURAH_COUNT && command.fromAyah >= 1 }
            }

            is Command.SleepTimer -> {
                DomainError.SleepTimerOutOfRange(command.minutes).takeUnless { command.minutes in Limits.SLEEP_MINUTES }
            }

            is Command.SeekTo -> {
                DomainError.SeekOutOfRange(command.seconds).takeUnless { command.seconds in 0..Limits.MAX_SEEK_SECONDS }
            }

            is Command.Tell -> {
                DomainError.NotUnderstood.takeIf { (command.topic == InfoTopic.PRAYER_TIME) != (command.prayer != null) }
            }

            is Command.OpenDebugging -> {
                DomainError.DebugWindowOutOfRange(command.minutes).takeUnless { command.minutes in Limits.DEBUG_WINDOW_MINUTES }
            }

            is Command.SeekBy -> {
                DomainError
                    .SeekOutOfRange(command.seconds)
                    .takeUnless { command.seconds != 0 && command.seconds in -Limits.MAX_SEEK_SECONDS..Limits.MAX_SEEK_SECONDS }
            }

            else -> {
                null
            }
        }

    private fun validateAll(
        commands: List<Command>,
        available: AvailableActions,
    ): Outcome<List<Command>> {
        for (command in commands) {
            val result = validate(command, available)
            if (result is Outcome.Failure) return result
        }
        return Outcome.Success(commands)
    }

    private fun appError(
        app: KnownApp,
        available: AvailableActions,
    ): DomainError? = DomainError.AppNotInstalled(app).takeUnless { app in available.installedApps }

    private fun queryError(query: String): DomainError? =
        when {
            query.isBlank() -> DomainError.QueryBlank
            query.trim().length > Limits.MAX_QUERY_LENGTH -> DomainError.QueryTooLong(query.trim().length)
            else -> null
        }

    /** The free text of a message, an announcement or a question. */
    private fun spokenText(command: Command): String =
        when (command) {
            is Command.ShowMessage -> command.text
            is Command.Announce -> command.text
            is Command.Ask -> command.question
            else -> ""
        }

    /** A question may be as long as anything said; a message must fit on the screen. */
    private fun textLimit(command: Command): Int = if (command is Command.Ask) Limits.MAX_UTTERANCE_LENGTH else Limits.MAX_MESSAGE_LENGTH

    private fun messageError(
        text: String,
        limit: Int = Limits.MAX_MESSAGE_LENGTH,
    ): DomainError? =
        when {
            text.isBlank() -> DomainError.MessageBlank
            text.trim().length > limit -> DomainError.MessageTooLong(text.trim().length)
            else -> null
        }
}
