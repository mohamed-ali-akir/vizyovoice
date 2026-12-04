package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.port.outbound.Interpretation
import dev.vizyovoice.domain.port.outbound.InterpreterPort

/**
 * Chain of responsibility: the primary interpreter (LLM) answers first; the fallback (rules) takes over when
 * the primary is unavailable (the result is then flagged offline) or does not recognize the request.
 */
class FallbackInterpreter(
    private val primary: InterpreterPort,
    private val fallback: InterpreterPort,
) : InterpreterPort {
    override suspend fun interpret(
        text: String,
        available: AvailableActions,
    ): Interpretation =
        when (val first = safely(Interpretation.Unavailable("primary crashed")) { primary.interpret(text, available) }) {
            is Interpretation.Understood -> {
                if (first.commands.isNotEmpty()) first else secondOpinion(text, available, offline = false)
            }

            is Interpretation.NotUnderstood -> {
                secondOpinion(text, available, offline = false)
            }

            is Interpretation.Unavailable -> {
                secondOpinion(text, available, offline = true)
            }
        }

    override suspend fun isOnline(): Boolean = safely(false) { primary.isOnline() }

    private suspend fun secondOpinion(
        text: String,
        available: AvailableActions,
        offline: Boolean,
    ): Interpretation =
        when (val second = safely(Interpretation.Unavailable("fallback crashed")) { fallback.interpret(text, available) }) {
            is Interpretation.Understood -> second.copy(offline = offline)
            is Interpretation.NotUnderstood -> Interpretation.NotUnderstood(offline)
            is Interpretation.Unavailable -> second
        }
}
