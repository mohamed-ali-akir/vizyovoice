package dev.vizyovoice.domain.port.outbound

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command

/** Turns free text into candidate commands. Implemented by the LLM adapter and by the rules adapter. */
interface InterpreterPort {
    suspend fun interpret(
        text: String,
        available: AvailableActions,
    ): Interpretation

    /** Cheap reachability probe used by the status endpoint. */
    suspend fun isOnline(): Boolean = true
}

sealed interface Interpretation {
    /** Candidate commands, still to be validated by the domain. [offline] = produced by the fallback. */
    data class Understood(
        val commands: List<Command>,
        val offline: Boolean = false,
    ) : Interpretation

    /** The request is off-topic or not recognized. [offline] = the fallback answered because the primary was down. */
    data class NotUnderstood(
        val offline: Boolean = false,
    ) : Interpretation

    /** The interpreter could not answer (timeout, invalid output, network down). */
    data class Unavailable(
        val reason: String,
    ) : Interpretation
}
