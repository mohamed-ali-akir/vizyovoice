package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command

/** "coupe le son", "silence", "mute" → volume 0. */
internal object MuteRule : ClauseRule {
    private val PATTERNS =
        listOf(
            Regex("(?:coupe|coupes|couper|enleve|enlever|retire) $SOUND"),
            Regex("silence|mute|muet|chut"),
            Regex("(?:$PUT )?(?:$SOUND )?en (?:sourdine|muet|mute)"),
        )

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? = if (PATTERNS.any { it.matches(clause.numeric) }) Command.SetVolume(0) else null
}

/** "mets le son à 40", "volume 40", "son à 40 %" → absolute volume. Bounds are left to the domain. */
internal object SetVolumeRule : ClauseRule {
    private val PATTERN =
        Regex("(?:(?:$PUT|$UP|$DOWN|regle|regler|passe) )?$SOUND (?:(?:a|au|sur) )?(?:niveau )?(?<level>\\d+)(?: pourcent| pour cent)?")

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? =
        PATTERN
            .matchEntire(clause.numeric)
            ?.intGroup("level")
            ?.let(Command::SetVolume)
}

/** "monte le son", "un peu moins fort", "beaucoup plus fort", "baisse le son de 20" → relative volume. */
internal object AdjustVolumeRule : ClauseRule {
    private const val STEP = 10
    private const val BIG_STEP = 20

    private val EXPLICIT = Regex("(?<dir>$UP|$DOWN) $SOUND de (?<delta>\\d+)(?: pourcent| pour cent| points?)?")
    private val INTENSITY = Regex("\\b(?:un petit peu|un peu|beaucoup|encore|tres|bien)\\b")
    private val SPACES = Regex(" +")
    private val UP_VERB = Regex(UP)
    private val PATTERNS =
        listOf(
            Regex("(?<dir>$UP|$DOWN)(?: $SOUND)?"),
            Regex("(?:(?:$PUT|parle) )?(?:$SOUND )?(?<dir>plus|moins) fort"),
            Regex("(?<dir>plus|moins) de (?:son|volume)"),
        )

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? {
        EXPLICIT.matchEntire(clause.numeric)?.let { match ->
            val delta = match.intGroup("delta") ?: return null
            return Command.AdjustVolume(sign(match) * delta)
        }
        val words = clause.numeric.split(" ")
        val core =
            clause.numeric
                .replace(INTENSITY, " ")
                .replace(SPACES, " ")
                .trim()
        val match = PATTERNS.firstNotNullOfOrNull { it.matchEntire(core) } ?: return null
        val step = if ("beaucoup" in words) BIG_STEP else STEP
        return Command.AdjustVolume(sign(match) * step)
    }

    private fun sign(match: MatchResult): Int {
        val direction = match.groups["dir"]?.value.orEmpty()
        return if (direction == "plus" || UP_VERB.matches(direction)) 1 else -1
    }
}

internal fun MatchResult.intGroup(name: String): Int? = groups[name]?.value?.toIntOrNull()
