package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.Limits
import dev.vizyovoice.domain.port.outbound.Interpretation
import dev.vizyovoice.domain.port.outbound.InterpreterPort

/**
 * Offline French interpreter based on fixed phrasings. It is the fallback when the LLM is unreachable.
 *
 * The utterance is cut into clauses ("et", "puis", commas); each clause must match a rule, otherwise the whole
 * utterance is [Interpretation.NotUnderstood]: a half-understood sentence is never partly executed.
 * Values are not bounded here: the domain validates them and explains refusals.
 */
class RulesInterpreter : InterpreterPort {
    /** Saved macros first so that a user's macro name wins over a built-in phrasing; the "mode X" catch-all last. */
    private val rules: List<ClauseRule> =
        listOf(
            KnownMacroRule,
            MuteRule,
            SetVolumeRule,
            AdjustVolumeRule,
            MediaRule,
            SleepTimerRule,
            LaunchAppRule,
            SearchRule,
            ShowMessageRule,
            ModeRule,
        )

    override suspend fun interpret(
        text: String,
        available: AvailableActions,
    ): Interpretation {
        val clauses = ClauseSplitter.split(text)
        if (clauses.isEmpty() || clauses.size > Limits.MAX_COMMANDS_PER_UTTERANCE) return Interpretation.NotUnderstood()
        val commands = clauses.map { parse(it, available) ?: return Interpretation.NotUnderstood() }
        return Interpretation.Understood(commands)
    }

    private fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? = rules.firstNotNullOfOrNull { it.parse(clause, available) }
}
