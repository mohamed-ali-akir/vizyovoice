package dev.vizyovoice.adapters.weather

import dev.vizyovoice.domain.model.DayForecast
import dev.vizyovoice.domain.model.Sky
import dev.vizyovoice.domain.model.Weather
import io.kotest.matchers.shouldBe
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

/** Forecasts read from Open-Meteo's answer (shape of December 2026), kept for half an hour, given stale offline. */
class OpenMeteoWeatherTest {
    private var now = 0L
    private var requests = 0
    private var answer: Pair<HttpStatusCode, String> = HttpStatusCode.OK to BODY

    private val weather =
        OpenMeteoWeather(
            MockEngine { request ->
                requests++
                request.url.parameters["latitude"] shouldBe "46.78"
                respond(answer.second, answer.first)
            },
            nowMillis = { now },
        )

    @Test
    fun `current weather with today's and tomorrow's forecast, rounded`(): Unit =
        runBlocking {
            weather.current() shouldBe
                Weather(
                    "Chalon",
                    temperature = 5,
                    sky = Sky.CLOUDY,
                    today = DayForecast(2, 8, Sky.RAIN, 40),
                    tomorrow = DayForecast(-1, 6, Sky.CLEAR, 0),
                )
        }

    @Test
    fun `one request per half hour, the last forecast offline for six hours, then nothing`(): Unit =
        runBlocking {
            weather.current()
            now = 29 * 60_000L
            weather.current()
            requests shouldBe 1

            answer = HttpStatusCode.ServiceUnavailable to ""
            now = 31 * 60_000L
            weather.current()?.temperature shouldBe 5
            requests shouldBe 2
            now = 7 * 60 * 60_000L
            weather.current() shouldBe null
        }

    @Test
    fun `a changed answer gives nothing`(): Unit =
        runBlocking {
            answer = HttpStatusCode.OK to """{"error":true,"reason":"changed"}"""
            weather.current() shouldBe null
        }

    @Test
    fun `weather codes`() {
        OpenMeteoWeather.sky(0) shouldBe Sky.CLEAR
        OpenMeteoWeather.sky(2) shouldBe Sky.PARTLY_CLOUDY
        OpenMeteoWeather.sky(45) shouldBe Sky.FOG
        OpenMeteoWeather.sky(53) shouldBe Sky.DRIZZLE
        OpenMeteoWeather.sky(63) shouldBe Sky.RAIN
        OpenMeteoWeather.sky(86) shouldBe Sky.SNOW
        OpenMeteoWeather.sky(81) shouldBe Sky.SHOWERS
        OpenMeteoWeather.sky(95) shouldBe Sky.STORM
    }

    private companion object {
        const val BODY = """{"latitude":46.78,"longitude":4.85,"timezone":"Europe/Paris",
"current_units":{"temperature_2m":"°C","weather_code":"wmo code"},
"current":{"time":"2026-12-05T10:00","interval":900,"temperature_2m":5.4,"weather_code":3},
"daily":{"time":["2026-12-05","2026-12-06"],"temperature_2m_max":[8.2,5.6],"temperature_2m_min":[1.6,-0.7],
"weather_code":[61,0],"precipitation_probability_max":[40,0]}}"""
    }
}
