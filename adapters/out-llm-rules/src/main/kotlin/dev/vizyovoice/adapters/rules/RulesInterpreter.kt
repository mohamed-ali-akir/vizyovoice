package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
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
            // Only while a video grid is on screen, so that "la 5" or "suivante" mean nothing else then.
            PickVideoRule,
            BrowseVideosRule,
            FindChannelRule,
            DisableDebuggingRule,
            MuteRule,
            SetVolumeRule,
            AdjustVolumeRule,
            MediaRule,
            SleepTimerRule,
            SeekToRule,
            ReciteRule,
            PlayVideoRule,
            LaunchAppRule,
            SearchRule,
            InfoRule,
            RemindRule,
            AnnounceRule,
            ShowMessageRule,
            // After the reminders and messages: "annonce qu'il va pleuvoir" is an announcement.
            WeatherRule,
            // Last but one: "va à gauche" or "clique sur Films" only when nothing more specific matched.
            NavigateRule,
            ClickTextRule,
            ModeRule,
        )

    override suspend fun interpret(
        text: String,
        available: AvailableActions,
    ): Interpretation {
        val clauses = ClauseSplitter.split(text)
        // More than 5 clauses are still parsed: the domain then answers "Trop d'actions…", clearer than "pas compris".
        // A hard cap keeps pathological inputs cheap.
        if (clauses.isEmpty() || clauses.size > MAX_CLAUSES) return Interpretation.NotUnderstood()
        val commands = clauses.map { parse(it, available) }
        if (commands.all { it != null }) return Interpretation.Understood(commands.filterNotNull())
        // A reminder keeps its own "et" and commas: try the whole sentence as one.
        val reminder = RemindRule.parse(ClauseSplitter.whole(text), available)
        return if (reminder != null) Interpretation.Understood(listOf(reminder)) else Interpretation.NotUnderstood()
    }

    private fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? = rules.firstNotNullOfOrNull { it.parse(clause, available) }

    private companion object {
        const val MAX_CLAUSES = 20
    }
}
