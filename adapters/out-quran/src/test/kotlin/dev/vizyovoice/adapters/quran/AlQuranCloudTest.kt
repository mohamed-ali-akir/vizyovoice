package dev.vizyovoice.adapters.quran

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class AlQuranCloudTest {
    @TempDir
    lateinit var dir: File

    private val ikhlas = checkNotNull(javaClass.getResource("/surah-112.json")).readText()
    private val requests = mutableListOf<String>()

    @Volatile private var online = true

    private fun quran() =
        AlQuranCloud(
            MockEngine { request ->
                requests += request.url.toString()
                if (online) respond(ikhlas) else respondError(HttpStatusCode.ServiceUnavailable)
            },
            cacheDir = dir,
        )

    @Test
    fun `a surah has its Arabic text, French meaning and verse audio`(): Unit =
        runBlocking {
            val surah = quran().surah(112).shouldNotBeNull()
            requests.single() shouldBe "https://api.alquran.cloud/v1/surah/112/editions/quran-uthmani,fr.hamidullah,ar.alafasy"
            surah.name shouldBe "Al-Ikhlaas"
            surah.ayahs.size shouldBe 4
            surah.ayahs.first().number shouldBe 1
            surah.ayahs.first().french shouldStartWith "Dis"
            // The basmala that opens verse 1 in the Uthmani edition is not shown as part of the verse ("qul").
            surah.ayahs.first().arabic shouldStartWith "قُلْ"
            surah.ayahs.first().audioUrl shouldStartWith "https://cdn.islamic.network/quran/audio/"
        }

    @Test
    fun `a surah read once works offline`(): Unit =
        runBlocking {
            quran().surah(112).shouldNotBeNull()
            online = false
            val again = quran()
            again
                .surah(112)
                .shouldNotBeNull()
                .ayahs.size shouldBe 4
            requests.size shouldBe 1
        }

    @Test
    fun `no network and no cache, a wrong surah or a bad number give null`(): Unit =
        runBlocking {
            online = false
            quran().surah(112).shouldBeNull()
            online = true
            // The answer is surah 112, not the one asked: refused.
            quran().surah(1).shouldBeNull()
            quran().surah(0).shouldBeNull()
            quran().surah(115).shouldBeNull()
            AlQuranCloud.parse("<html>", 112).shouldBeNull()
        }
}
