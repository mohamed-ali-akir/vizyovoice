package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.port.outbound.Interpretation
import dev.vizyovoice.domain.port.outbound.InterpreterPort

/**
 * Asks the exact interpreter (fixed French phrasings) first. When it understands the whole sentence and every
 * command is valid, its answer is used as is: "monte le son à 70" sets 70 %, never what an LLM guesses, and the
 * LLM round trip is saved. Anything else goes to the general interpreter (LLM, then rules).
 */
class ExactFirstInterpreter(
    private val exact: InterpreterPort,
    private val general: InterpreterPort,
    private val validator: CommandValidator,
) : InterpreterPort {
    override suspend fun interpret(
        text: String,
        available: AvailableActions,
    ): Interpretation {
        val first = safely<Interpretation>(Interpretation.Unavailable("exact interpreter crashed")) { exact.interpret(text, available) }
        if (first is Interpretation.Understood && first.commands.isNotEmpty() && allValid(first, available)) {
            return first.copy(offline = false)
        }
        return general.interpret(text, available)
    }

    override suspend fun isOnline(): Boolean = general.isOnline()

    /** An unknown macro or an uninstalled app may be a wording the LLM maps better ("mode cinéma" → "mode film"). */
    private fun allValid(
        interpretation: Interpretation.Understood,
        available: AvailableActions,
    ): Boolean = interpretation.commands.all { validator.validate(it, available) is Outcome.Success }
}
