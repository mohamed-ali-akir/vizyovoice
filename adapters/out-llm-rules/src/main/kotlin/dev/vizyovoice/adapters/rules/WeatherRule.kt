package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.InfoTopic

/**
 * "quel temps fait-il ?", "la météo de demain", "il va pleuvoir ?", "quelle température ?": answered from the
 * forecast. "temps" alone is too common ("le temps de manger"), so it needs "quel" or a verb of weather.
 */
internal object WeatherRule : ClauseRule {
    private val WEATHER =
        Regex(
            "(?:^| )(?:meteo|quel temps|quelle temperature|temperature dehors|temps (?:qu )?(?:il )?(?:fait|fera|va faire)|" +
                "temps fait il|temps va t il faire|temps fera t il|(?:il )?va (?:t il )?pleuvoir|va t il pleuvoir|pleuvoir demain|" +
                "il pleut|fait il (?:froid|chaud|beau)|il fait (?:froid|chaud|beau) dehors|(?:il )?va faire (?:beau|froid|chaud)|" +
                "fera t il (?:beau|froid|chaud)|il neige|va t il neiger|il va neiger)(?: |$)",
        )
    private val TOMORROW = Regex("(?:^| )demain(?: |$)")

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? {
        if (!WEATHER.containsMatchIn(clause.keys)) return null
        return Command.Tell(if (TOMORROW.containsMatchIn(clause.keys)) InfoTopic.WEATHER_TOMORROW else InfoTopic.WEATHER)
    }
}
