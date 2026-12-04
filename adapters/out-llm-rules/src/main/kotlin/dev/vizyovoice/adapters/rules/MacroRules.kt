package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command

private val ACTIVATION = Regex("(?:$START|passe en|passer en)(?: (?:le|la|en))? (?<name>.+)")

/**
 * A clause equal to a saved macro name, ignoring case and accents, optionally after "lance le" / "active le"…
 * Returns the name exactly as stored, so the domain finds it.
 */
internal object KnownMacroRule : ClauseRule {
    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? {
        val byKey = available.macroNames.associateBy(Tokenizer::keysOf)
        val spoken =
            ACTIVATION
                .matchEntire(clause.keys)
                ?.groups
                ?.get("name")
                ?.value
        val name = byKey[clause.keys] ?: spoken?.let(byKey::get)
        return name?.let(Command::RunMacro)
    }
}

/** "mode X" for an unknown X: still a macro request, so the domain can answer that the macro does not exist. */
internal object ModeRule : ClauseRule {
    private val PATTERN = Regex("(?:(?:$START|passe|passer)(?: (?:le|en))? )?(?<name>mode .+)")

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? =
        PATTERN
            .matchEntire(clause.keys)
            ?.groups
            ?.get("name")
            ?.let { Command.RunMacro(it.value) }
}
