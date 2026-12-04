package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Command

/**
 * Commands served by assistant services rather than device ports (security, prayer times...).
 * Returns the French phrase to show, a business failure, or null when the command is not handled here.
 */
fun interface AssistantActions {
    suspend fun run(command: Command): Outcome<String>?

    companion object {
        val NONE = AssistantActions { null }

        /** First service that handles the command wins. */
        fun of(vararg services: AssistantActions) = AssistantActions { command -> services.firstNotNullOfOrNull { it.run(command) } }
    }
}
