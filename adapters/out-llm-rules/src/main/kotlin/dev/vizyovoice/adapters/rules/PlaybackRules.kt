package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.MediaAction

/** "pause", "reprends", "avance", "reviens en arrière"… → media actions; "avance de 2 minutes" → a move by that duration. */
internal object MediaRule : ClauseRule {
    private const val TARGET =
        "(?: (?:la video|le film|la lecture|l episode|la musique|la recitation|le coran|la sourate))?(?: rapide(?:ment)?)?"
    private const val AMOUNT = "(?: (?:de |d )?(?<amount>.+))?"

    private val SOFTENERS = Regex("\\b(?:un petit peu|un peu)\\b")
    private val SPACES = Regex(" +")
    private val PATTERNS =
        listOf(
            Regex("(?:(?:$PUT|fais|faire) )?(?:(?:en|sur) )?pause") to MediaAction.PAUSE,
            Regex("(?:stop|stoppe|stopper|arrete|arreter)$TARGET") to MediaAction.PAUSE,
            Regex("(?:reprends|reprend|reprendre|continue|continuer|relance|relancer|joue|play|lecture|$PUT (?:en )?lecture)$TARGET") to
                MediaAction.PLAY,
            Regex("(?:enleve|enlever|retire|retirer) (?:la )?pause") to MediaAction.PLAY,
        )
    private val SEEKS =
        listOf(
            Regex("(?:avance|avances|avancer|va plus loin|saute|sauter)$TARGET$AMOUNT") to MediaAction.SEEK_FWD,
            Regex("(?:recule|recules|reculer|rembobine|rembobiner|(?:reviens|revenir|retourne|retour|va) en arriere)$TARGET$AMOUNT") to
                MediaAction.SEEK_BACK,
        )

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? {
        val text =
            clause.numeric
                .replace(SOFTENERS, " ")
                .replace(SPACES, " ")
                .trim()
        return PATTERNS.firstOrNull { (pattern, _) -> pattern.matches(text) }?.let { Command.Media(it.second) } ?: seek(text)
    }

    /** "avance à 10 minutes" is a position, left to [SeekToRule]; an unreadable amount is not understood. */
    private fun seek(text: String): Command? {
        for ((pattern, action) in SEEKS) {
            val match = pattern.matchEntire(text) ?: continue
            val amount = match.groups["amount"]?.value ?: return Command.Media(action)
            return Durations.secondsOf(amount)?.let { Command.SeekBy(if (action == MediaAction.SEEK_BACK) -it else it) }
        }
        return null
    }
}

/** "éteins dans 30 minutes", "mets en veille dans 1 heure", "minuteur 45 min" → sleep timer in minutes. */
internal object SleepTimerRule : ClauseRule {
    private const val MINUTES_PER_HOUR = 60L
    private const val HALF_HOUR = 30
    private const val OFF =
        "(?:eteins|eteint|eteindre|$PUT en veille|mettre en veille|mise en veille|passe en veille|veille|coupe tout|arrete tout)"
    private const val DEVICE = "(?: (?:toi|tout|le projecteur|le videoprojecteur|la tele|l ecran))?"
    private const val WHEN = "(?:dans|d ici|au bout de)"

    private val PATTERNS =
        listOf(
            Regex("$OFF$DEVICE $WHEN (?<duration>.+)"),
            Regex("$WHEN (?<duration>.+?) $OFF$DEVICE"),
            Regex(
                "(?:(?:$PUT|lance|lancer|programme|programmer|active|activer|regle|regler) )?(?:(?:un|le) )?" +
                    "(?:minuteur|minuterie|timer)(?: (?:de|pour|dans|a))? (?<duration>.+)",
            ),
        )
    private val DURATION =
        Regex(
            "(?:une )?demi heure" +
                "|(?<minutes>\\d+|une?) (?:minutes?|mn|mins?)" +
                "|(?<hours>\\d+|une?) (?:heures?|h)(?:(?: et)? (?<extra>\\d+|demie?)(?: minutes?| mn| min)?)?",
        )

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? {
        val duration =
            PATTERNS
                .firstNotNullOfOrNull { it.matchEntire(clause.numeric) }
                ?.groups
                ?.get("duration")
                ?.value ?: return null
        return minutesOf(duration)?.let(Command::SleepTimer)
    }

    private fun minutesOf(duration: String): Int? {
        val match = DURATION.matchEntire(duration) ?: return null
        val minutes = match.groups["minutes"]?.value
        val hours = match.groups["hours"]?.value
        return when {
            minutes != null -> countOf(minutes)
            hours != null -> hoursToMinutes(hours, match.groups["extra"]?.value)
            else -> HALF_HOUR
        }
    }

    private fun hoursToMinutes(
        hours: String,
        extra: String?,
    ): Int? {
        val count = countOf(hours) ?: return null
        val added = if (extra == null) 0 else countOf(extra) ?: return null
        return (count * MINUTES_PER_HOUR + added).takeIf { it <= Int.MAX_VALUE }?.toInt()
    }

    /** Digits, "un"/"une" (kept as words by [FrenchNumbers]) or "demi"/"demie" (30 minutes, after an hour). */
    private fun countOf(word: String): Int? =
        when (word) {
            "un", "une" -> 1
            "demi", "demie" -> HALF_HOUR
            else -> word.toIntOrNull()
        }
}
