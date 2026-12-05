package dev.vizyovoice.adapters.http

import dev.vizyovoice.contracts.Api
import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.Feedback
import dev.vizyovoice.domain.model.HubStatus
import dev.vizyovoice.domain.model.KidMode
import dev.vizyovoice.domain.model.KidModeStatus
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.port.inbound.ManageKidMode
import dev.vizyovoice.domain.port.inbound.ManageMacros
import dev.vizyovoice.domain.port.inbound.ObserveFeedback
import dev.vizyovoice.domain.port.inbound.ShowOnScreen
import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/** In-memory use cases: the HTTP adapter is tested alone, the domain has its own tests. */
class FakeUseCases {
    val utterances = mutableListOf<String>()
    val commands = mutableListOf<Command>()
    val macros = linkedMapOf<String, Macro>()
    val events = MutableSharedFlow<Feedback>(extraBufferCapacity = 8)

    val observe =
        object : ObserveFeedback {
            override val feedback: SharedFlow<Feedback> = events
        }

    val manageMacros =
        object : ManageMacros {
            override suspend fun list(): List<Macro> = macros.values.toList()

            override suspend fun save(macro: Macro): Outcome<Macro> =
                if (macro.commands.isEmpty()) {
                    Outcome.Failure(DomainError.MacroSizeInvalid(0))
                } else {
                    Outcome.Success(macro.copy(name = Macro.normalizeName(macro.name))).also { macros[it.value.name] = it.value }
                }

            override suspend fun delete(name: String): Outcome<Unit> =
                if (macros.remove(Macro.normalizeName(name)) !=
                    null
                ) {
                    Outcome.Success(Unit)
                } else {
                    Outcome.Failure(DomainError.UnknownMacro(name))
                }
        }

    val shownOnScreen = mutableListOf<String>()

    val showOnScreen =
        object : ShowOnScreen {
            override suspend fun message(
                from: String,
                text: String,
            ) = shown("message $from: $text", text.isNotBlank())

            override suspend fun photo(
                from: String,
                caption: String?,
                image: ByteArray,
            ) = shown("photo $from: $caption (${image.size} B)", image.isNotEmpty())

            private fun shown(
                what: String,
                ok: Boolean,
            ): Feedback {
                if (!ok) return Feedback(false, DomainError.MessageBlank.message, error = DomainError.MessageBlank)
                shownOnScreen += what
                return Feedback(true, what)
            }
        }

    val routines = linkedMapOf<String, dev.vizyovoice.domain.model.Routine>()

    val manageRoutines =
        object : dev.vizyovoice.domain.port.inbound.ManageRoutines {
            override suspend fun list() = routines.values.toList()

            override suspend fun save(routine: dev.vizyovoice.domain.model.Routine): Outcome<dev.vizyovoice.domain.model.Routine> =
                if (routine.minuteOfDay !in 0..1439) {
                    Outcome.Failure(DomainError.RoutineTimeInvalid(routine.minuteOfDay))
                } else {
                    Outcome.Success(routine).also { routines[routine.name] = routine }
                }

            override suspend fun delete(name: String): Outcome<Unit> =
                if (routines.remove(name) != null) Outcome.Success(Unit) else Outcome.Failure(DomainError.UnknownRoutine(name))
        }

    var prayerAlerts =
        dev.vizyovoice.domain.model
            .PrayerAlerts()

    val managePrayerAlerts =
        object : dev.vizyovoice.domain.port.inbound.ManagePrayerAlerts {
            override suspend fun alerts() = prayerAlerts

            override suspend fun save(changes: dev.vizyovoice.domain.model.PrayerAlerts) =
                dev.vizyovoice.domain.model
                    .PrayerAlerts(prayerAlerts.modes + changes.modes)
                    .also { prayerAlerts = it }
                    .let { Outcome.Success(it) }
        }

    var kidMode = KidMode()

    val manageKidMode =
        object : ManageKidMode {
            override suspend fun status() = KidModeStatus(kidMode, 12)

            override suspend fun save(mode: KidMode): Outcome<KidModeStatus> =
                if (mode.dailyMinutes in KidMode.MINUTES) {
                    kidMode = mode
                    Outcome.Success(status())
                } else {
                    Outcome.Failure(DomainError.KidModeInvalid("Le temps d'écran va de 15 à 600 minutes par jour."))
                }
        }

    fun dependencies() =
        HttpDependencies(
            handleUtterance = { text ->
                utterances += text
                Feedback(
                    success = true,
                    message = "Pause",
                    executed = listOf(Command.Media(dev.vizyovoice.domain.model.MediaAction.PAUSE)),
                    utterance = text,
                )
            },
            executeCommand = { command ->
                commands += command
                if (command is Command.SetVolume && command.level > 100) {
                    Feedback(
                        false,
                        DomainError.VolumeOutOfRange(command.level).message,
                        error = DomainError.VolumeOutOfRange(command.level),
                    )
                } else {
                    Feedback(true, "ok", executed = listOf(command))
                }
            },
            manageMacros = manageMacros,
            getStatus = { HubStatus("0.1.0", 42, setOf(KnownApp.NETFLIX, KnownApp.YOUTUBE), aiOnline = true) },
            observeFeedback = observe,
            household = HouseholdServices(showOnScreen, manageRoutines, managePrayerAlerts, manageKidMode),
        )
}

fun ApplicationTestBuilder.jsonClient(): HttpClient =
    createClient {
        install(ContentNegotiation) { json(Api.json) }
        install(io.ktor.client.plugins.websocket.WebSockets)
    }
