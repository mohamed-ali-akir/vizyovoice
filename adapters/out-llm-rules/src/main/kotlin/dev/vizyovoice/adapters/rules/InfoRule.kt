package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.InfoTopic
import dev.vizyovoice.domain.model.Prayer

/**
 * Questions answered from data: "c'est quand le Maghrib ?", "prochaine prière", "horaires de prière",
 * "date hégirienne", "c'est quand l'iftar ?", "le Ramadan commence quand ?". Spoken prayer names vary a lot
 * through speech recognition ("Maghreb", "Aïcha", "Sobh"): each prayer accepts its usual French spellings.
 * Iftar, suhour, Ramadan and Hijri words only count in a question ("bon Ramadan à papa" is a message, not a question),
 * and spellings that are also ordinary words ("Aïcha") need one too.
 */
internal object InfoRule : ClauseRule {
    private val PRAYER_NAMES: Map<Prayer, String> =
        mapOf(
            Prayer.FAJR to "fajr|fadjr|fajer|fedjr|sobh|sobhe|soubh|subh",
            Prayer.SHURUQ to "chourouq|chourouk|shourouk|chorouk|shuruq|lever du soleil",
            Prayer.DHUHR to "dohr|dhor|dhohr|dhuhr|duhr|douhr|zuhr|zohr",
            Prayer.ASR to "asr|aser|asser|aasr|el asr",
            Prayer.MAGHRIB to "maghrib|maghreb|moghreb|maghrab|magrib|mahgrib|maghrebe",
            Prayer.ISHA to "icha|isha|ichaa|el icha",
        )

    /** Spellings that are also first names or words: only in a question about time. */
    private val AMBIGUOUS_NAMES: Map<Prayer, String> = mapOf(Prayer.ISHA to "aicha")
    private val NAMED = PRAYER_NAMES.mapValues { (_, names) -> Regex("(?:^| )(?:$names)(?: |$)") }
    private val AMBIGUOUS = AMBIGUOUS_NAMES.mapValues { (_, names) -> Regex("(?:^| )(?:$names)(?: |$)") }

    /** The prayer name said alone, with at most an article: "Maghrib ?", "le Dohr". */
    private val ALONE = PRAYER_NAMES.mapValues { (_, names) -> Regex("^(?:le |la |l )?(?:$names)$") }

    /** Words that make a sentence a question about time ("c'est quand", "à quelle heure", "il reste combien"). */
    private val WHEN = Regex("(?:^| )(?:quand|heure|heures|horaire|horaires|combien|reste|dans combien)(?: |$)")

    /** Any question cue, for the Ramadan and calendar words: time words plus "quel", "commence", "c'est quoi"… */
    private val QUESTION =
        Regex(
            "(?:^| )(?:quand|heure|heures|horaire|horaires|combien|reste|quel|quelle|quels|quelles|" +
                "commence|commencer|debut|c est quoi|on est)(?: |$)",
        )
    private val IFTAR = Regex("(?:^| )(?:iftar|ftour|f tour|fatour|rupture du jeune)(?: |$)")
    private val SUHOOR = Regex("(?:^| )(?:suhoor|suhour|sohour|souhour|sahour|shour|imsak)(?: |$)")
    private val RAMADAN = Regex("(?:^| )(?:ramadan|ramadhan|ramdan)(?: |$)")
    private val HIJRI = Regex("hegir|calendrier (?:musulman|islamique|arabe)|date (?:musulmane|islamique)")
    private const val PRAYER = "(?:la |les )?(?:prieres?|salat|sala)"
    private val NEXT = Regex("(?:^| )prochaine (?:priere|salat|sala)|quelle (?:est la )?priere|c est quand $PRAYER$|$PRAYER c est quand$")
    private val ONE_PRAYER = Regex("(?:^| )(?:la )?(?:priere|salat|sala)(?: |$)")
    private val ALL =
        Regex("(?:horaires?|heures?) (?:de |des |du )?$PRAYER|$PRAYER (?:d aujourd hui|du jour|de la journee)|toutes les prieres")

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? {
        val keys = clause.keys
        val calendar = calendarTopic(keys)?.takeIf { QUESTION.containsMatchIn(keys) }
        return when {
            calendar != null -> Command.Tell(calendar)
            ALL.containsMatchIn(keys) -> Command.Tell(InfoTopic.PRAYER_TIMES)
            NEXT.containsMatchIn(keys) -> Command.Tell(InfoTopic.NEXT_PRAYER)
            else -> namedPrayer(keys) ?: nextFromQuestion(keys)
        }
    }

    private fun calendarTopic(keys: String): InfoTopic? =
        when {
            IFTAR.containsMatchIn(keys) -> InfoTopic.IFTAR
            SUHOOR.containsMatchIn(keys) -> InfoTopic.SUHOOR
            RAMADAN.containsMatchIn(keys) -> InfoTopic.RAMADAN
            HIJRI.containsMatchIn(keys) -> InfoTopic.HIJRI_DATE
            else -> null
        }

    /** A prayer name in a question about time, or said alone ("Maghrib ?"). */
    private fun namedPrayer(keys: String): Command? {
        ALONE.entries.firstOrNull { it.value.matches(keys) }?.let { return Command.Tell(InfoTopic.PRAYER_TIME, it.key) }
        if (!WHEN.containsMatchIn(keys)) return null
        val prayer = (NAMED.entries + AMBIGUOUS.entries).firstOrNull { it.value.containsMatchIn(keys) }?.key ?: return null
        return Command.Tell(InfoTopic.PRAYER_TIME, prayer)
    }

    /** "à quelle heure est la prière", "la prière c'est à quelle heure": the next one. */
    private fun nextFromQuestion(keys: String): Command? =
        if (ONE_PRAYER.containsMatchIn(keys) && WHEN.containsMatchIn(keys)) Command.Tell(InfoTopic.NEXT_PRAYER) else null
}
