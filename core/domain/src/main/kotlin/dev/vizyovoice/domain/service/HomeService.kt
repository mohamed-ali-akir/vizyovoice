package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.DailyVerse
import dev.vizyovoice.domain.model.DayForecast
import dev.vizyovoice.domain.model.HomeDay
import dev.vizyovoice.domain.model.InfoTopic
import dev.vizyovoice.domain.model.Weather
import dev.vizyovoice.domain.port.inbound.HomeBoard
import dev.vizyovoice.domain.port.outbound.QuranPort
import dev.vizyovoice.domain.port.outbound.WeatherPort
import java.time.LocalDate

/** "quel temps fait-il ?", "il va pleuvoir demain ?": answered from the forecast, never by the LLM. */
class WeatherService(
    private val weather: WeatherPort,
) : AssistantActions {
    override suspend fun run(command: Command): Outcome<String>? {
        if (command !is Command.Tell || command.topic !in TOPICS) return null
        val current = safely<Weather?>(null) { weather.current() }
        val phrase =
            when {
                current == null -> null
                command.topic == InfoTopic.WEATHER -> nowPhrase(current)
                else -> current.tomorrow?.let { "Demain à ${current.place} : ${dayPhrase(it)}" }
            }
        return phrase?.let { Outcome.Success(it) } ?: Outcome.Failure(DomainError.WeatherUnavailable)
    }

    private companion object {
        val TOPICS = setOf(InfoTopic.WEATHER, InfoTopic.WEATHER_TOMORROW)
    }
}

/** "À Chalon, il fait 5 degrés, nuageux. Aujourd'hui : pluie, entre 2 et 8 degrés, 40 % de risque de pluie." */
internal fun nowPhrase(weather: Weather): String =
    "À ${weather.place}, il fait ${degrees(weather.temperature)}, ${weather.sky.label}. Aujourd'hui : ${dayPhrase(weather.today)}"

internal fun dayPhrase(day: DayForecast): String {
    val rain =
        day.rainChance
            ?.takeIf { it > 0 }
            ?.let { ", $it % de risque de pluie" }
            .orEmpty()
    return "${day.sky.label}, entre ${day.min} et ${degrees(day.max)}$rain."
}

private fun degrees(value: Int): String = if (value in -1..1) "$value degré" else "$value degrés"

/** The home screen of the projector: dates, next prayer, weather and a verse, each part failing alone. */
class HomeService(
    private val prayers: PrayerService,
    private val weather: WeatherPort,
    private val quran: QuranPort,
) : HomeBoard {
    override suspend fun day(): HomeDay {
        val now = prayers.now()
        val next =
            prayers.nextPrayer()?.let { moment ->
                "${moment.prayer.label} à ${hm(moment.at)}, ${until(now, moment.at)}"
            }
        return HomeDay(longDate(now.toLocalDate()).replaceFirstChar(Char::uppercase), prayers.hijriLabel(now.toLocalDate()), next)
    }

    override suspend fun weather(): Weather? = safely<Weather?>(null) { weather.current() }

    override suspend fun verse(): DailyVerse? {
        val (surahNumber, ayahNumber) = DailyVerses.of(prayers.now().toLocalDate())
        val surah = safely(null) { quran.surah(surahNumber) } ?: return null
        val ayah = surah.ayahs.getOrNull(ayahNumber - 1) ?: return null
        return DailyVerse("${surah.name}, $surahNumber:$ayahNumber", ayah.arabic, ayah.french)
    }
}

/**
 * Verses for the home screen, one a day in turn: short, well known, about patience, mercy, gratitude and parents,
 * so that each one reads whole from the sofa (no verse cut in the middle of a story).
 */
internal object DailyVerses {
    private val REFERENCES: List<Pair<Int, Int>> =
        listOf(
            2 to 152,
            2 to 153,
            2 to 155,
            2 to 156,
            2 to 186,
            2 to 201,
            2 to 45,
            3 to 8,
            3 to 31,
            3 to 134,
            3 to 139,
            3 to 173,
            3 to 200,
            6 to 162,
            7 to 56,
            8 to 46,
            9 to 51,
            10 to 62,
            11 to 114,
            12 to 87,
            13 to 28,
            14 to 7,
            14 to 41,
            16 to 18,
            16 to 97,
            16 to 128,
            17 to 24,
            17 to 80,
            18 to 10,
            20 to 25,
            21 to 107,
            23 to 118,
            25 to 63,
            25 to 74,
            28 to 24,
            29 to 69,
            33 to 41,
            35 to 34,
            39 to 53,
            40 to 60,
            41 to 34,
            49 to 10,
            49 to 13,
            50 to 16,
            51 to 56,
            55 to 13,
            55 to 60,
            65 to 3,
            67 to 2,
            71 to 28,
            87 to 14,
            89 to 27,
            89 to 28,
            93 to 3,
            93 to 5,
            94 to 5,
            94 to 6,
            112 to 1,
            112 to 4,
        )

    fun of(date: LocalDate): Pair<Int, Int> = REFERENCES[Math.floorMod(date.toEpochDay(), REFERENCES.size)]
}
