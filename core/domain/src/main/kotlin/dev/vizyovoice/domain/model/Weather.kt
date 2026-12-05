package dev.vizyovoice.domain.model

/** The sky as the family says it, from the forecast's weather code. */
enum class Sky(
    val label: String,
) {
    CLEAR("ciel dégagé"),
    PARTLY_CLOUDY("quelques nuages"),
    CLOUDY("nuageux"),
    FOG("brouillard"),
    DRIZZLE("bruine"),
    RAIN("pluie"),
    SHOWERS("averses"),
    SNOW("neige"),
    STORM("orage"),
}

/** One day of forecast: rounded temperatures in °C, and the highest chance of rain in % when known. */
data class DayForecast(
    val min: Int,
    val max: Int,
    val sky: Sky,
    val rainChance: Int? = null,
)

/** Weather at home now, with today's and tomorrow's forecast. */
data class Weather(
    val place: String,
    val temperature: Int,
    val sky: Sky,
    val today: DayForecast,
    val tomorrow: DayForecast? = null,
)

/** A verse shown on the home screen, the same all day. */
data class DailyVerse(
    val reference: String,
    val arabic: String,
    val french: String,
)

/** The home screen's line about today: dates and the next prayer when the timetable is known. */
data class HomeDay(
    val date: String,
    val hijri: String,
    val nextPrayer: String?,
)
