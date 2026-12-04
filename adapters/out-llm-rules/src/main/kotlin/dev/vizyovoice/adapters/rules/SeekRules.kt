package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command

/** Reads a spoken duration in seconds: "10 minutes", "1 heure 20", "2 minutes 30 secondes", "une heure et demie". */
internal object Durations {
    private const val HOUR = 3600
    private const val MINUTE = 60
    private const val SECOND = 1
    private const val HALF_HOUR = 1800
    private const val HALF = 30L
    private val HALF_HOUR_WORDING = Regex("(?:une )?demi heure")
    private val UNITS =
        mapOf(
            "heure" to HOUR,
            "heures" to HOUR,
            "h" to HOUR,
            "minute" to MINUTE,
            "minutes" to MINUTE,
            "min" to MINUTE,
            "mins" to MINUTE,
            "mn" to MINUTE,
            "seconde" to SECOND,
            "secondes" to SECOND,
            "sec" to SECOND,
            "s" to SECOND,
        )
    private val HALVES = setOf("demi", "demie")

    /** Null unless the whole text is a duration; a bare trailing number takes the next smaller unit ("1 heure 20"). */
    fun secondsOf(text: String): Int? {
        if (HALF_HOUR_WORDING.matches(text)) return HALF_HOUR
        val parts = parts(text.split(' ').filter { it.isNotEmpty() && it != "et" }) ?: return null
        val decreasing = parts.zipWithNext().all { (bigger, smaller) -> smaller.second < bigger.second }
        val total = parts.sumOf { (count, unit) -> count * unit }
        return total.takeIf { parts.isNotEmpty() && decreasing && it <= Int.MAX_VALUE }?.toInt()
    }

    /** (count, unit in seconds) pairs; "et demie" is 30 of the unit below the previous one. */
    private fun parts(words: List<String>): List<Pair<Long, Int>>? {
        val parts = mutableListOf<Pair<Long, Int>>()
        var index = 0
        while (index < words.size) {
            val (part, used) = partAt(words, index, parts.lastOrNull()?.second) ?: return null
            parts += part
            index += used
        }
        return parts
    }

    /** The part starting at [index] and how many words it uses, or null when the words are not a duration. */
    private fun partAt(
        words: List<String>,
        index: Int,
        previousUnit: Int?,
    ): Pair<Pair<Long, Int>, Int>? {
        val word = words[index]
        val unit = words.getOrNull(index + 1)?.let(UNITS::get)
        val below = smallerThan(previousUnit)
        val count = countOf(word)?.toLong()
        return when {
            word in HALVES -> below?.let { (HALF to it) to 1 }
            count == null -> null
            unit != null -> (count to unit) to 2
            index == words.lastIndex -> below?.let { (count to it) to 1 }
            else -> null
        }
    }

    private fun smallerThan(unit: Int?): Int? =
        when (unit) {
            HOUR -> MINUTE
            MINUTE -> SECOND
            else -> null
        }

    private fun countOf(word: String): Int? =
        when (word) {
            "un", "une" -> 1
            else -> word.toIntOrNull()
        }
}

/** "mets la vidéo à 10 minutes", "va à 1 heure 20", "reviens au début" → absolute position in the playing video. */
internal object SeekToRule : ClauseRule {
    private const val VERB =
        "(?:$PUT|va|vas|aller|passe|passer|saute|sauter|avance|avancer|reviens|revenir|retourne|retourner|" +
            "reprends|reprendre|lance|lancer|demarre|demarrer|commence|commencer|place|positionne)"
    private const val TARGET = "(?: (?:la video|le film|la lecture|l episode|la musique))?"
    private val AT = Regex("(?:$VERB$TARGET )?(?:a|au) (?<duration>.+)")
    private val START =
        listOf(
            Regex("(?:$VERB$TARGET )?au debut(?: (?:de la video|du film|de l episode))?"),
            Regex("(?:recommence|recommencer|reprends|reprendre|relance|relancer)$TARGET (?:depuis le|du|au) debut"),
        )

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? {
        val text = clause.numeric
        if (START.any { it.matches(text) }) return Command.SeekTo(0)
        val duration =
            AT
                .matchEntire(text)
                ?.groups
                ?.get("duration")
                ?.value ?: return null
        return Durations.secondsOf(duration)?.let(Command::SeekTo)
    }
}
