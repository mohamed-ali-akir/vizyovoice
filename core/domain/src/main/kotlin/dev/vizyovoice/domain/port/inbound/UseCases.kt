package dev.vizyovoice.domain.port.inbound

import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.Feedback
import dev.vizyovoice.domain.model.HubStatus
import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.model.PairingChallenge
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/** Text → interpretation → validation → execution → feedback. */
fun interface HandleUtterance {
    suspend operator fun invoke(text: String): Feedback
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
    /** PIN currently on screen, or null. */
    val challenge: StateFlow<PairingChallenge?>

    suspend fun startPairing(): PairingChallenge

    /** @return the bearer token (only time it is ever available in clear). */
    suspend fun pair(
        pin: String,
        deviceName: String,
    ): Outcome<String>

    suspend fun isAuthorized(token: String): Boolean
}

fun interface GetStatus {
    suspend operator fun invoke(): HubStatus
}

/** Stream of every feedback produced by the hub (phone WebSocket, overlay). */
interface ObserveFeedback {
    val feedback: SharedFlow<Feedback>
}
