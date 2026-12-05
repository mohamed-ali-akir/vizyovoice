package dev.vizyovoice.domain

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Ayah
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.DailyVerse
import dev.vizyovoice.domain.model.DayForecast
import dev.vizyovoice.domain.model.HomeDay
import dev.vizyovoice.domain.model.InfoTopic
import dev.vizyovoice.domain.model.Sky
import dev.vizyovoice.domain.model.Surah
import dev.vizyovoice.domain.model.Weather
import dev.vizyovoice.domain.port.outbound.QuranPort
import dev.vizyovoice.domain.port.outbound.WeatherPort
import dev.vizyovoice.domain.service.AssistantActions
import dev.vizyovoice.domain.service.DailyVerses
import dev.vizyovoice.domain.service.HomeService
import dev.vizyovoice.domain.service.PrayerService
import dev.vizyovoice.domain.service.WeatherService
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class HomeServiceTest {
    private val clock = FakeClock()
    private val times = FakePrayerTimes()
    private val prayers = PrayerService(times, clock)
    private var online = true
    private var forecast: Weather? =
        Weather("Chalon", 5, Sky.CLOUDY, DayForecast(2, 8, Sky.RAIN, 40), DayForecast(-1, 6, Sky.CLEAR, 0))
    private val weather = WeatherPort { forecast }
    private val quran =
        QuranPort { number ->
            if (online) {
                Surah(
                    number,
                    "سورة",
                    "Sourate $number",
                    (1..300).map { Ayah(it, "آية $it", "verset $it", "https://cdn/$it.mp3") },
                )
            } else {
                null
            }
        }
    private val home = HomeService(prayers, weather, quran)
    private val voice = WeatherService(weather)

    private fun at(text: String) {
        clock.now =
            LocalDateTime
                .parse(text)
                .atZone(FakePrayerTimes.PARIS)
                .toInstant()
                .toEpochMilli()
    }

    @Test
    fun `the day line gives both dates and the next prayer, the dates alone without a timetable`(): Unit =
        runBlocking {
            at("2026-12-04T14:00")
            home.day() shouldBe HomeDay("Vendredi 4 décembre 2026", "24 Joumada al-akhira 1448", "Asr à 14 h 35, dans 35 min")
            times.available = false
            home.day().nextPrayer shouldBe null
        }

    @Test
    fun `one verse a day, the same all day, each of the list in turn, nothing offline`(): Unit =
        runBlocking {
            at("2026-12-04T07:00")
            val (surah, ayah) = DailyVerses.of(LocalDate.of(2026, 12, 4))
            val verse = DailyVerse("Sourate $surah, $surah:$ayah", "آية $ayah", "verset $ayah")
            home.verse() shouldBe verse
            at("2026-12-04T23:59")
            home.verse() shouldBe verse
            val days = (0L until 59L).map { DailyVerses.of(LocalDate.of(2026, 1, 1).plusDays(it)) }
            days.toSet().size shouldBe 59
            online = false
            home.verse() shouldBe null
        }

    @Test
    fun `weather by voice, today or tomorrow, and a clear failure offline`(): Unit =
        runBlocking {
            voice.run(Command.Tell(InfoTopic.WEATHER)) shouldBe
                Outcome.Success("À Chalon, il fait 5 degrés, nuageux. Aujourd'hui : pluie, entre 2 et 8 degrés, 40 % de risque de pluie.")
            voice.run(Command.Tell(InfoTopic.WEATHER_TOMORROW)) shouldBe
                Outcome.Success("Demain à Chalon : ciel dégagé, entre -1 et 6 degrés.")
            voice.run(Command.Tell(InfoTopic.HIJRI_DATE)) shouldBe null
            // Wired like the hub: the prayer service leaves weather questions to the weather service, whatever the order.
            val chain = AssistantActions.of(prayers, voice)
            chain.run(Command.Tell(InfoTopic.WEATHER_TOMORROW)) shouldBe voice.run(Command.Tell(InfoTopic.WEATHER_TOMORROW))
            home.weather() shouldBe forecast
            forecast = null
            voice.run(Command.Tell(InfoTopic.WEATHER)) shouldBe Outcome.Failure(DomainError.WeatherUnavailable)
            home.weather() shouldBe null
        }
}
