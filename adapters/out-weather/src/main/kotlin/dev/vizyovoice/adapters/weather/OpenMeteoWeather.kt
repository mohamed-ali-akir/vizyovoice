package dev.vizyovoice.adapters.weather

import dev.vizyovoice.domain.model.DayForecast
import dev.vizyovoice.domain.model.Sky
import dev.vizyovoice.domain.model.Weather
import dev.vizyovoice.domain.port.outbound.WeatherPort
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import kotlin.math.roundToInt

/**
 * Weather from Open-Meteo (free, no key, no account). A forecast is kept [FRESH_MILLIS] so that the home screen and
 * voice questions share one request; offline, the last one read is still given for [STALE_MILLIS].
 */
class OpenMeteoWeather(
    engine: HttpClientEngine,
    private val place: Place = Place.CHALON,
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
) : WeatherPort {
    /** Where the family lives: the name said in answers and its coordinates. */
    data class Place(
        val name: String,
        val latitude: Double,
        val longitude: Double,
    ) {
        companion object {
            val CHALON = Place("Chalon", 46.78, 4.85)
        }
    }

    private val client = HttpClient(engine) { expectSuccess = false }
    private val lock = Mutex()
    private var last: Pair<Weather, Long>? = null

    override suspend fun current(): Weather? =
        lock.withLock {
            val now = nowMillis()
            last?.takeIf { now - it.second < FRESH_MILLIS }?.let { return@withLock it.first }
            val fresh = download()?.let(::parse)
            if (fresh != null) {
                last = fresh to now
                return@withLock fresh
            }
            last?.takeIf { now - it.second < STALE_MILLIS }?.first
        }

    private suspend fun download(): String? =
        try {
            withTimeout(timeoutMillis) {
                val response =
                    client.get(
                        "$baseUrl/v1/forecast?latitude=${place.latitude}&longitude=${place.longitude}" +
                            "&current=temperature_2m,weather_code" +
                            "&daily=temperature_2m_max,temperature_2m_min,weather_code,precipitation_probability_max" +
                            "&timezone=auto&forecast_days=2",
                    )
                if (response.status.isSuccess()) response.bodyAsText() else null
            }
        } catch (_: TimeoutCancellationException) {
            null
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            null
        }

    internal fun parse(body: String): Weather? {
        val forecast =
            try {
                json.decodeFromString<Forecast>(body)
            } catch (_: SerializationException) {
                return null
            } catch (_: IllegalArgumentException) {
                return null
            }
        val today = forecast.daily.day(0) ?: return null
        return Weather(place.name, forecast.current.temperature.roundToInt(), sky(forecast.current.code), today, forecast.daily.day(1))
    }

    @Serializable
    internal data class Forecast(
        val current: Current,
        val daily: Daily,
    )

    @Serializable
    internal data class Current(
        @SerialName("temperature_2m") val temperature: Double,
        @SerialName("weather_code") val code: Int,
    )

    @Serializable
    internal data class Daily(
        @SerialName("temperature_2m_max") val max: List<Double?>,
        @SerialName("temperature_2m_min") val min: List<Double?>,
        @SerialName("weather_code") val code: List<Int?>,
        @SerialName("precipitation_probability_max") val rain: List<Int?> = emptyList(),
    ) {
        fun day(index: Int): DayForecast? {
            val low = min.getOrNull(index) ?: return null
            val high = max.getOrNull(index) ?: return null
            return DayForecast(low.roundToInt(), high.roundToInt(), sky(code.getOrNull(index) ?: CLOUDY_CODE), rain.getOrNull(index))
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.open-meteo.com"
        private const val DEFAULT_TIMEOUT_MILLIS = 8_000L
        private const val FRESH_MILLIS = 30 * 60_000L
        private const val STALE_MILLIS = 6 * 60 * 60_000L
        private const val CLOUDY_CODE = 3
        private val json = Json { ignoreUnknownKeys = true }

        /** WMO weather codes, as Open-Meteo documents them. */
        @Suppress("MagicNumber")
        internal fun sky(code: Int): Sky =
            when (code) {
                0 -> Sky.CLEAR
                1, 2 -> Sky.PARTLY_CLOUDY
                45, 48 -> Sky.FOG
                in 51..57 -> Sky.DRIZZLE
                in 61..67 -> Sky.RAIN
                in 71..77, 85, 86 -> Sky.SNOW
                in 80..82 -> Sky.SHOWERS
                in 95..99 -> Sky.STORM
                else -> Sky.CLOUDY
            }

        fun create(): OpenMeteoWeather = OpenMeteoWeather(OkHttp.create())
    }
}
