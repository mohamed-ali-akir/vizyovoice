package dev.vizyovoice.adapters.quran

import dev.vizyovoice.domain.model.Ayah
import dev.vizyovoice.domain.model.Surah
import dev.vizyovoice.domain.port.outbound.QuranPort
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Quran from the free alquran.cloud API (no key): Uthmani text, Hamidullah's French translation and Mishary Alafasy's
 * verse-by-verse audio, in one request per surah. Each surah read is kept in [cacheDir]: the text never changes, so
 * a surah heard once works offline (the audio still streams from the CDN).
 */
class AlQuranCloud(
    engine: HttpClientEngine,
    private val cacheDir: File,
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
) : QuranPort {
    private val client = HttpClient(engine) { expectSuccess = false }
    private val lock = Mutex()

    override suspend fun surah(number: Int): Surah? {
        if (number !in 1..SURAH_COUNT) return null
        return lock.withLock { cached(number) ?: download(number) }
    }

    private suspend fun cached(number: Int): Surah? =
        withContext(Dispatchers.IO) {
            val file = cacheFile(number)
            if (!file.isFile) return@withContext null
            parse(file.readText(), number)
        }

    private suspend fun download(number: Int): Surah? {
        val body =
            try {
                withTimeout(timeoutMillis) {
                    val response = client.get("$baseUrl/v1/surah/$number/editions/$EDITIONS")
                    if (response.status.isSuccess()) response.bodyAsText() else null
                }
            } catch (_: TimeoutCancellationException) {
                null
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                null
            } ?: return null
        val surah = parse(body, number) ?: return null
        withContext(Dispatchers.IO) {
            runCatching {
                cacheDir.mkdirs()
                val tmp = File(cacheDir, "surah-$number.json.tmp")
                tmp.writeText(body)
                tmp.renameTo(cacheFile(number))
            }
        }
        return surah
    }

    private fun cacheFile(number: Int) = File(cacheDir, "surah-$number.json")

    companion object {
        const val DEFAULT_BASE_URL = "https://api.alquran.cloud"
        private const val EDITIONS = "quran-uthmani,fr.hamidullah,ar.alafasy"
        private const val DEFAULT_TIMEOUT_MILLIS = 10_000L
        private const val SURAH_COUNT = 114
        private val json = Json { ignoreUnknownKeys = true }

        /** The three editions of surah [number], or null when the answer is not that (error, other surah, truncated). */
        private const val TAWBA = 9

        /** "Bismillah ir-rahman ir-rahim" as the Uthmani edition writes it. */
        private const val BASMALA =
            "\u0628\u0650\u0633\u0652\u0645\u0650 " +
                "\u0671\u0644\u0644\u0651\u064e\u0647\u0650 " +
                "\u0671\u0644\u0631\u0651\u064e\u062d\u0652\u0645\u064e\u0670\u0646\u0650 " +
                "\u0671\u0644\u0631\u0651\u064e\u062d\u0650\u064a\u0645\u0650"

        internal fun parse(
            body: String,
            number: Int,
        ): Surah? {
            val editions = decode(body) ?: return null
            val arabic = editions["quran-uthmani"]
            val french = editions["fr.hamidullah"]
            val audio = editions["ar.alafasy"]
            if (arabic == null || french == null || audio == null) return null
            val parts = listOf(arabic, french, audio)
            if (arabic.ayahs.isEmpty() || parts.any { it.number != number || it.ayahs.size != arabic.ayahs.size }) return null
            val ayahs =
                arabic.ayahs.indices.map { i ->
                    val text = arabic.ayahs[i].text
                    // The Uthmani edition opens verse 1 of every surah but Al-Fatiha and At-Tawba with the basmala:
                    // it is not part of the verse, nor of its French meaning shown under it.
                    val verse = if (i == 0 && number != 1 && number != TAWBA) text.removePrefix(BASMALA).trim() else text
                    Ayah(arabic.ayahs[i].numberInSurah, verse, french.ayahs[i].text, audio.ayahs[i].audio.orEmpty())
                }
            // Only the reciter's HTTPS audio is ever streamed.
            return Surah(number, arabic.name, arabic.englishName, ayahs).takeIf { s -> s.ayahs.all { it.audioUrl.startsWith("https://") } }
        }

        private fun decode(body: String): Map<String, EditionSurah>? =
            try {
                json.decodeFromString(Response.serializer(), body).data.associateBy { it.edition.identifier }
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }

        fun create(cacheDir: File): AlQuranCloud = AlQuranCloud(OkHttp.create(), cacheDir)
    }

    @Serializable
    internal data class Response(
        val data: List<EditionSurah>,
    )

    @Serializable
    internal data class EditionSurah(
        val number: Int,
        val name: String,
        val englishName: String,
        val edition: Edition,
        val ayahs: List<RawAyah>,
    )

    @Serializable
    internal data class Edition(
        val identifier: String,
    )

    @Serializable
    internal data class RawAyah(
        val numberInSurah: Int,
        val text: String,
        val audio: String? = null,
    )
}
