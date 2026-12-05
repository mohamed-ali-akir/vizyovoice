package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command

/**
 * "récite la sourate Yassine", "mets la sourate 36 à partir du verset 10", "récite Al Kahf". Without the word
 * "sourate" only the verb "réciter" is taken, so that "mets X" still searches a video.
 */
internal object ReciteRule : ClauseRule {
    private const val RECITE = "(?:recite|recites|recitez|reciter)"
    private const val VERB = "(?:$RECITE|lis|lit|lire|mets|met|mettre|joue|lance|ecoute|ecouter|fais ecouter)"
    private const val PRONOUN = "(?: (?:moi|nous))?"
    private const val FROM = "(?: (?:a partir du|a partir de|depuis le|des le|au) verset (?<from>\\d{1,3}))?"
    private val PATTERNS =
        listOf(
            Regex("$VERB$PRONOUN(?: (?:la|une))? (?:sourate|surat|surah|sura|soura)(?: (?:de|d))? (?<name>.+?)$FROM"),
            Regex("$RECITE$PRONOUN (?<name>.+?)$FROM"),
        )

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? =
        PATTERNS.firstNotNullOfOrNull { pattern ->
            val match = pattern.matchEntire(clause.numeric) ?: return@firstNotNullOfOrNull null
            val surah = SurahNames.number(match.groups["name"]!!.value) ?: return@firstNotNullOfOrNull null
            val from = match.groups["from"]?.value?.toIntOrNull() ?: 1
            Command.Recite(surah, from)
        }
}
