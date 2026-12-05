package dev.vizyovoice.domain.port.inbound

import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.DailyVerse
import dev.vizyovoice.domain.model.Feedback
import dev.vizyovoice.domain.model.HomeDay
import dev.vizyovoice.domain.model.HubStatus
import dev.vizyovoice.domain.model.KidMode
import dev.vizyovoice.domain.model.KidModeStatus
import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.model.PairingChallenge
import dev.vizyovoice.domain.model.PairingState
import dev.vizyovoice.domain.model.PrayerAlerts
import dev.vizyovoice.domain.model.Routine
import dev.vizyovoice.domain.model.Weather
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/** Text → interpretation → validation → execution → feedback. */
fun interface HandleUtterance {
    suspend operator fun invoke(text: String): Feedback
}

/** What the projector's home screen shows; each part is null when its source cannot be read. */
interface HomeBoard {
    suspend fun day(): HomeDay

    suspend fun weather(): Weather?

    suspend fun verse(): DailyVerse?
}

/** A direct command from a remote button, without any interpreter. */
fun interface ExecuteCommand {
    suspend operator fun invoke(command: Command): Feedback
}

interface ManageMacros {
    suspend fun list(): List<Macro>

    suspend fun save(macro: Macro): Outcome<Macro>

    suspend fun delete(name: String): Outcome<Unit>
}

interface PairDevice {
    /** PIN on screen, or how the last one ended (paired or burned), so the UI can tell them apart. */
    val state: StateFlow<PairingState>

    suspend fun startPairing(): PairingChallenge

    /** Withdraws the PIN on screen (the pairing screen was left). Non-suspending: called from UI disposal. */
    fun cancelPairing()

    /** @return the bearer token (only time it is ever available in clear). */
    suspend fun pair(
        pin: String,
        deviceName: String,
    ): Outcome<String>

    suspend fun isAuthorized(token: String): Boolean
}

interface ManageRoutines {
    suspend fun list(): List<Routine>

    suspend fun save(routine: Routine): Outcome<Routine>

    suspend fun delete(name: String): Outcome<Unit>
}

/** Kid mode settings and today's screen time, from the parents' phone. */
interface ManageKidMode {
    suspend fun status(): KidModeStatus

    /** Replaces the settings; refused when out of bounds. */
    suspend fun save(mode: KidMode): Outcome<KidModeStatus>
}

/** Per-prayer alert settings, from the phone. */
interface ManagePrayerAlerts {
    suspend fun alerts(): PrayerAlerts

    /** Changes the prayers in [changes] only, the others keep their mode; returns every prayer's mode. */
    suspend fun save(changes: PrayerAlerts): Outcome<PrayerAlerts>
}

/** A phone sends a message or a photo to the big screen ("Envoyer sur l'écran"). */
interface ShowOnScreen {
    suspend fun message(
        from: String,
        text: String,
    ): Feedback

    suspend fun photo(
        from: String,
        caption: String?,
        image: ByteArray,
    ): Feedback
}

fun interface GetStatus {
    suspend operator fun invoke(): HubStatus
}

/** Stream of every feedback produced by the hub (phone WebSocket, overlay). */
interface ObserveFeedback {
    val feedback: SharedFlow<Feedback>
}
