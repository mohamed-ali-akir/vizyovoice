package dev.vizyovoice.adapters.voice

import io.kotest.matchers.shouldBe
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.util.Collections

class PiperSpeechTest {
    private val wav = "RIFF\u0000\u0000\u0000\u0000WAVEfmt data".toByteArray(Charsets.ISO_8859_1)
    private val requests: MutableList<String> = Collections.synchronizedList(mutableListOf())
    private val played: MutableList<ByteArray> = Collections.synchronizedList(mutableListOf())

    @Volatile private var url: String? = "http://192.168.1.43:5002/"

    @Volatile private var answer: () -> ByteArray = { wav }

    @Volatile private var status = HttpStatusCode.OK
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @AfterEach
    fun stop() = scope.cancel()

    private fun speech(player: suspend (ByteArray) -> Unit = { played += it }) =
        PiperSpeech(
            MockEngine { request ->
                val text = String(request.body.toByteArray(), Charsets.UTF_8)
                requests += "${request.url} $text"
                respond(answer(), status)
            },
            baseUrl = { url },
            player = player,
            scope = scope,
        )

    private suspend fun eventually(condition: () -> Boolean) =
        withTimeout(TIMEOUT) {
            while (!condition()) delay(STEP)
        }

    private fun saidTexts() = requests.map { it.substringAfter(":\"").substringBefore("\"") }

    @Test
    fun `asks the PC for the sentence and plays the WAV`(): Unit =
        runBlocking {
            speech().say("  Prochaine prière : Asr à 14 h 35  ")
            eventually { played.isNotEmpty() }
            requests shouldBe listOf("http://192.168.1.43:5002/speak {\"text\":\"Prochaine prière : Asr à 14 h 35\"}")
            played.single().contentEquals(wav) shouldBe true
        }

    @Test
    fun `speech off, server error or a non-WAV answer plays nothing`(): Unit =
        runBlocking {
            val speech = speech()
            url = null
            speech.say("éteint")
            delay(STEP * 5)
            requests.size shouldBe 0

            url = "http://pc:5002"
            status = HttpStatusCode.ServiceUnavailable
            speech.say("erreur")
            eventually { requests.size == 1 }
            delay(STEP * 5)
            status = HttpStatusCode.OK
            answer = { "<html>".toByteArray() }
            speech.say("pas un wav")
            eventually { requests.size == 2 }
            delay(STEP * 5)
            // A last valid sentence proves the queue went past the failures.
            answer = { wav }
            speech.say("ok")
            eventually { played.isNotEmpty() }
            saidTexts() shouldBe listOf("erreur", "pas un wav", "ok")
            played.size shouldBe 1
        }

    @Test
    fun `an oversized answer and a failing address setting play nothing`(): Unit =
        runBlocking {
            answer = { wav + ByteArray(PiperSpeech.MAX_WAV_BYTES.toInt()) }
            speech().fetch("trop long") shouldBe null
            val broken =
                PiperSpeech(MockEngine { respond(wav, HttpStatusCode.OK) }, { error("settings unreadable") }, { }, scope)
            broken.fetch("réglage illisible") shouldBe null
            answer = { wav }
            speech().fetch("ok")?.contentEquals(wav) shouldBe true
        }

    @Test
    fun `a failing player does not stop the next sentences`(): Unit =
        runBlocking {
            var calls = 0
            val speech =
                speech(player = {
                    calls++
                    if (calls == 1) error("audio busy") else played += it
                })
            speech.say("un")
            speech.say("deux")
            eventually { played.isNotEmpty() }
            calls shouldBe 2
        }

    @Test
    fun `a burst keeps only the newest sentences while one is being said`(): Unit =
        runBlocking {
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val speech =
                speech(player = {
                    played += it
                    started.complete(Unit)
                    release.await()
                })
            speech.say("0")
            started.await()
            (1..6).forEach { speech.say("$it") }
            release.complete(Unit)
            eventually { requests.size == 4 }
            saidTexts() shouldBe listOf("0", "4", "5", "6")
        }

    @Test
    fun `wav header check`() {
        PiperSpeech.isWav(wav) shouldBe true
        PiperSpeech.isWav("RIFF".toByteArray()) shouldBe false
        PiperSpeech.isWav("RIFF\u0000\u0000\u0000\u0000AVI LIST....".toByteArray()) shouldBe false
    }

    private companion object {
        const val TIMEOUT = 5_000L
        const val STEP = 10L
    }
}
