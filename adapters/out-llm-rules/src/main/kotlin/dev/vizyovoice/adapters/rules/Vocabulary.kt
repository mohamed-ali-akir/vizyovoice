package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp

// Regex fragments shared by the rules. They match folded text (lowercase, no accents, single spaces).

/** "mets", "mettre", "remets"… */
internal const val PUT = "(?:mets|met|mettre|remets|remettre)"

/** "le son", "du volume", "son"… */
internal const val SOUND = "(?:(?:le|du|au|ton) )?(?:son|volume)"

/** Verbs that raise the volume. */
internal const val UP = "(?:monte|montes|monter|augmente|augmentes|augmenter|remonte|remonter|hausse|pousse)"

/** Verbs that lower the volume. */
internal const val DOWN = "(?:baisse|baisses|baisser|diminue|diminues|diminuer|descends|descend|descendre|reduis|reduire)"

/** Verbs that start something: an app, a macro. */
internal const val START = "(?:lance|lances|lancer|ouvre|ouvres|ouvrir|demarre|demarrer|active|activer|$PUT)"

// Declared before APPS: top-level properties are initialized in file order.
private val WORD_BOUNDARY_IN_LABEL = Regex("(?<=.)(\\p{Lu})")

/** Spoken app names, built from [KnownApp.label]: "YouTube" also matches "you tube". */
internal val APPS: String = KnownApp.entries.joinToString("|", "(?:", ")") { spokenForm(it) }

/** "France TV" also matches "francetv" and "france t v". */
private fun spokenForm(app: KnownApp): String =
    app.label
        .replace(" ", "")
        .replace(WORD_BOUNDARY_IN_LABEL, " ?$1")
        .lowercase()

/** The app named by a match of [APPS]. */
internal fun appNamed(spoken: String): KnownApp? =
    KnownApp.entries.firstOrNull { it.label.lowercase().replace(" ", "") == spoken.replace(" ", "") }

/** Extracts a command from one clause, or returns null when the clause is not about this rule. */
internal fun interface ClauseRule {
    fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command?
}
