package dev.vizyovoice.adapters.mawaqit

import dev.vizyovoice.domain.model.Prayer
import dev.vizyovoice.domain.model.PrayerDay
import dev.vizyovoice.domain.port.outbound.PrayerTimesPort
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.coroutines.cancellation.CancellationException

/**
 * Prayer times of the family's mosque, read from its public Mawaqit page (the Mawaqit API requires an account).
 * The yearly timetable is cached in [cacheFile] and refreshed every few days: answers keep working offline,
 * and the page is fetched about twice a week, not at every question.
 */
class MawaqitPrayerTimes(
    engine: HttpClientEngine,
    private val slug: suspend () -> String,
    private val cacheFile: File,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
) : PrayerTimesPort {
    private val client =
        HttpClient(engine) {
            expectSuccess = false
            defaultRequest {
                header(HttpHeaders.UserAgent, USER_AGENT)
                header(HttpHeaders.AcceptLanguage, "fr-FR,fr;q=0.9")
            }
        }
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()
    private var memory: MosqueTimetable? = null
    private var lastFailure: Pair<String, Long>? = null

    override suspend fun day(date: LocalDate): PrayerDay? {
        val timetable = timetable() ?: return null
        val times = rawDay(timetable, date)?.let { raw -> runCatching { raw.map(::time) }.getOrNull() } ?: return null
        return PrayerDay(date, Prayer.entries.zip(times).toMap(), timetable.jumua?.let { runCatching { time(it) }.getOrNull() })
    }

    /** 29 February, absent from a timetable written for a common year, takes the 28th's times. */
    private fun rawDay(
        timetable: MosqueTimetable,
        date: LocalDate,
    ): List<String>? {
        val month = timetable.calendar.getOrNull(date.monthValue - 1) ?: return null
        return (date.dayOfMonth downTo maxOf(1, date.dayOfMonth - 1)).firstNotNullOfOrNull { month[it.toString()] }
    }

    override suspend fun zone(): ZoneId = timetable()?.timezone?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()

    override suspend fun hijriAdjustment(): Int = timetable()?.hijriAdjustment ?: 0

    /** Name of the mosque, for the settings screen. */
    suspend fun mosqueName(): String? = timetable()?.name

    /**
     * Cached timetable, fetched when missing, stale or for another mosque. A failed fetch keeps the old copy and
     * is not retried for a while, so that a question asked without Internet never waits on the network twice.
     * With a stale copy at hand the wait is also shorter: the old times are still right to the minute or so.
     */
    suspend fun timetable(): MosqueTimetable? =
        lock.withLock {
            val wanted = slug().trim()
            val current = memory ?: readCache().also { memory = it }
            val usable = current?.takeIf { it.slug == wanted }
            val now = nowMillis()
            if (usable != null && now - usable.fetchedAtMillis < REFRESH_AFTER_MILLIS) return usable
            if (recentlyFailed(wanted, now, if (usable != null) RETRY_STALE_MILLIS else RETRY_EMPTY_MILLIS)) return usable
            val fresh = fetch(wanted, if (usable != null) minOf(timeoutMillis, STALE_TIMEOUT_MILLIS) else timeoutMillis)
            if (fresh != null) {
                memory = fresh
                lastFailure = null
                writeCache(fresh)
            } else {
                lastFailure = wanted to now
            }
            fresh ?: usable
        }

    private fun recentlyFailed(
        slug: String,
        now: Long,
        window: Long,
    ): Boolean = lastFailure?.let { (failedSlug, at) -> failedSlug == slug && now - at < window } == true

    private suspend fun fetch(
        slug: String,
        timeout: Long,
    ): MosqueTimetable? =
        try {
            withTimeout(timeout) {
                val response = client.get("$BASE/$slug")
                if (!response.status.isSuccess()) return@withTimeout null
                MawaqitPage.parse(response.bodyAsText(), slug)?.copy(fetchedAtMillis = nowMillis())
            }
        } catch (_: TimeoutCancellationException) {
            null
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") _: Exception,
        ) {
            null
        }

    private suspend fun readCache(): MosqueTimetable? =
        withContext(Dispatchers.IO) {
            runCatching { json.decodeFromString(MosqueTimetable.serializer(), cacheFile.readText()) }.getOrNull()
        }

    private suspend fun writeCache(timetable: MosqueTimetable) {
        withContext(Dispatchers.IO) {
            runCatching {
                val temp = File(cacheFile.parentFile, cacheFile.name + ".tmp")
                temp.writeText(json.encodeToString(MosqueTimetable.serializer(), timetable))
                if (!temp.renameTo(cacheFile)) {
                    cacheFile.delete()
                    temp.renameTo(cacheFile)
                }
            }
        }
    }

    private fun time(text: String): LocalTime = LocalTime.parse(text.padStart(TIME_LENGTH, '0'))

    companion object {
        const val DEFAULT_SLUG = "m-essalam-cs"
        private const val BASE = "https://mawaqit.net/fr"
        private const val DEFAULT_TIMEOUT_MILLIS = 15_000L
        private const val REFRESH_AFTER_MILLIS = 3 * 24 * 60 * 60 * 1000L
        private const val STALE_TIMEOUT_MILLIS = 4_000L
        private const val RETRY_STALE_MILLIS = 30 * 60 * 1000L
        private const val RETRY_EMPTY_MILLIS = 60 * 1000L
        private const val TIME_LENGTH = 5
        private const val USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36"

        fun create(
            slug: suspend () -> String,
            cacheFile: File,
        ): MawaqitPrayerTimes = MawaqitPrayerTimes(OkHttp.create(), slug, cacheFile)
    }
}
