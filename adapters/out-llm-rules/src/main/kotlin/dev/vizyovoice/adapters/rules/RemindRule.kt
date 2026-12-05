package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command

/**
 * Spoken reminders, with the user's own words: "rappelle-moi à 18 h 30 de sortir le linge",
 * "rappelle à tout le monde à 21 h que demain il y a école", "tous les jours à 7 h rappelle-moi de prendre mes
 * médicaments", "rappelle-moi de sortir le linge à six heures du soir".
 */
internal object RemindRule : ClauseRule {
    private const val REMIND =
        "(?:rappelle|rappelles|rappeler|rappel|fais moi penser|fait moi penser)" +
            "(?: (?:moi|nous|(?:a )?(?:tout le monde|toute la famille|la famille)))?"
    private const val DAILY = "(?:tous les jours|chaque jour|tous les soirs|chaque soir|tous les matins|chaque matin)"
    private const val ABOUT = "(?:(?<about>de|d|que|qu) )?"
    private const val HALF = "et demie|et demi|et quart|moins le quart|moins quart"
    private const val PART_OF_DAY = "du matin|du soir|de l apres midi|de l aprem|ce soir|ce matin|cet apres midi|cette apres midi"
    private const val TODAY = "(?:(?<w>ce soir|ce matin|cet apres midi|cette apres midi) )?"
    private val NUMBER = FrenchNumbers.SMALL
    private val AT =
        "(?:a|vers) (?:(?<h>$NUMBER) (?:h|heure|heures)(?: (?<m>$NUMBER|$HALF|moins $NUMBER))?|" +
            "(?<noon>midi|minuit)(?: (?<nm>$HALF))?)(?: (?<part>$PART_OF_DAY))?"

    private const val WHEN =
        "(?:(?:demain|lundi|mardi|mercredi|jeudi|vendredi|samedi|dimanche)(?: (?:matin|soir|apres midi))?|" +
            "ce soir|ce matin|cet apres midi|cette apres midi)"

    /**
     * A day or a part of the day at either edge of the text ("… le linge demain à 8 h", "à 8 h vendredi d'appeler")
     * would change when the reminder fires: not supported, so not guessed. After "de" / "que" ("que demain il y a
     * école") or inside the message it is the user's words and stays.
     */
    private val LEADING = Regex("^(?:moins |$WHEN\\b)")
    private val TRAILING = Regex("\\b$WHEN$")

    private val PATTERNS =
        listOf(
            Regex("(?:(?<d1>$DAILY) )?$REMIND(?: (?<d2>$DAILY))? $TODAY$AT(?: (?<d3>$DAILY))? $ABOUT(?<text>.+)"),
            Regex("(?:(?<d1>$DAILY) )?$REMIND $TODAY$ABOUT(?<text>.+?) $AT(?: (?<d3>$DAILY))?"),
            Regex("(?:(?<d1>$DAILY) )?$TODAY$AT $REMIND $ABOUT(?<text>.+)"),
        )

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? {
        val match = PATTERNS.firstNotNullOfOrNull { it.matchEntire(clause.keys) } ?: return null
        val text = match.groups["text"]?.takeUnless { unsupported(it.value, group(match, "about") != null) } ?: return null
        val daily = DAILY_GROUPS.mapNotNull { group(match, it) }
        val evening = (daily + listOfNotNull(group(match, "w"), group(match, "part"))).any { EVENING.containsMatchIn(it) }
        val minuteOfDay = minuteOfDay(match, evening) ?: return null
        return Command.Remind(minuteOfDay, clause.original(text.range), daily.isNotEmpty())
    }

    private fun unsupported(
        text: String,
        introduced: Boolean,
    ): Boolean = TRAILING.containsMatchIn(text) || (!introduced && LEADING.containsMatchIn(text))

    /** A named group that may not exist in this pattern. */
    private fun group(
        match: MatchResult,
        name: String,
    ): String? = runCatching { match.groups[name]?.value }.getOrNull()

    private fun minuteOfDay(
        match: MatchResult,
        evening: Boolean,
    ): Int? {
        val hour = hourOf(match) ?: return null
        val minutes = minutesOf(match.groups["m"]?.value ?: match.groups["nm"]?.value) ?: return null
        val fullHour = if (evening && hour in 1 until NOON) hour + NOON else hour
        if (fullHour !in 0..LAST_HOUR || minutes !in -LAST_MINUTE..LAST_MINUTE) return null
        return Math.floorMod(fullHour * MINUTES_PER_HOUR + minutes, MINUTES_PER_DAY)
    }

    private fun hourOf(match: MatchResult): Int? =
        when (match.groups["noon"]?.value) {
            "midi" -> NOON
            "minuit" -> 0
            else -> match.groups["h"]?.value?.let(FrenchNumbers::parse)
        }

    /** "30", "trente", "et demie", "et quart", "moins le quart" (-15), "moins dix" (-10); 0 when absent. */
    private fun minutesOf(text: String?): Int? =
        when {
            text == null -> 0
            text.startsWith("et demi") -> HALF_HOUR
            text == "et quart" -> QUARTER
            text == "moins le quart" || text == "moins quart" -> -QUARTER
            text.startsWith("moins ") -> FrenchNumbers.parse(text.removePrefix("moins "))?.let { -it }
            else -> FrenchNumbers.parse(text)
        }

    private val DAILY_GROUPS = listOf("d1", "d2", "d3")
    private val EVENING = Regex("soir|apres midi|aprem")
    private const val NOON = 12
    private const val LAST_HOUR = 23
    private const val LAST_MINUTE = 59
    private const val HALF_HOUR = 30
    private const val QUARTER = 15
    private const val MINUTES_PER_HOUR = 60
    private const val MINUTES_PER_DAY = 24 * 60
}
