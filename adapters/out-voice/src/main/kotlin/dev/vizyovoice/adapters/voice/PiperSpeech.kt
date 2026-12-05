package dev.vizyovoice.adapters.voice

import dev.vizyovoice.domain.port.outbound.SpeechPort
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.contentLength
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.io.readByteArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlin.coroutines.cancellation.CancellationException

/**
 * Speech from the Piper server on the family PC (`tools/voice/voice_server.py`): `POST /speak {"text"}` returns
 * a WAV that [player] plays on the projector. Sentences wait in a short queue and are said one after the other;
 * when the queue is full the oldest is dropped, so a burst of answers never piles up minutes of speech.
 *
 * @param baseUrl the server address ("http://192.168.1.43:5002"), or null when speech is turned off.
 */
class PiperSpeech(
    engine: HttpClientEngine,
    private val baseUrl: suspend () -> String?,
    private val player: suspend (ByteArray) -> Unit,
    scope: CoroutineScope,
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
) : SpeechPort {
    private val client = HttpClient(engine) { expectSuccess = false }
    private val queue = Channel<String>(QUEUE_SIZE, BufferOverflow.DROP_OLDEST)

    init {
        scope.launch { for (text in queue) speak(text) }
    }

    override fun say(text: String) {
        val sentence = text.trim().take(MAX_TEXT)
        if (sentence.isNotEmpty()) queue.trySend(sentence)
    }

    private suspend fun speak(text: String) {
        val wav = fetch(text) ?: return
        try {
            player(wav)
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") _: Exception,
        ) {
            // A player failure must not stop the queue: the next sentence still gets its chance.
        }
    }

    /**
     * The WAV for [text], or null when speech is off, the server is unreachable, the answer is not a WAV or is larger
     * than [MAX_WAV_BYTES] (read at most that much, whatever the server claims).
     */
    internal suspend fun fetch(text: String): ByteArray? =
        try {
            val base = baseUrl()?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
            if (base == null) null else withTimeout(timeoutMillis) { download(base, text) }
        } catch (_: TimeoutCancellationException) {
            null
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") _: Exception,
        ) {
            null
        }

    private suspend fun download(
        base: String,
        text: String,
    ): ByteArray? {
        val response =
            client.post("$base/speak") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { put("text", JsonPrimitive(text)) }.toString())
            }
        val declared = response.contentLength() ?: 0L
        if (!response.status.isSuccess() || declared > MAX_WAV_BYTES) return null
        val bytes = response.bodyAsChannel().readRemaining(MAX_WAV_BYTES + 1).readByteArray()
        return bytes.takeIf { it.size <= MAX_WAV_BYTES && isWav(it) }
    }

    companion object {
        const val DEFAULT_PORT = 5002
        private const val DEFAULT_TIMEOUT_MILLIS = 8_000L
        private const val QUEUE_SIZE = 3
        private const val MAX_TEXT = 500

        /** 500 characters of speech last well under a minute: about 2.5 MB of 22 kHz mono WAV. */
        internal const val MAX_WAV_BYTES = 4L * 1024 * 1024
        private const val HEADER_SIZE = 12

        private const val TAG_LENGTH = 4
        private const val FORMAT_OFFSET = 8

        /** RIFF....WAVE header. */
        internal fun isWav(bytes: ByteArray): Boolean =
            bytes.size > HEADER_SIZE &&
                String(bytes, 0, TAG_LENGTH, Charsets.US_ASCII) == "RIFF" &&
                String(bytes, FORMAT_OFFSET, TAG_LENGTH, Charsets.US_ASCII) == "WAVE"

        fun create(
            baseUrl: suspend () -> String?,
            player: suspend (ByteArray) -> Unit,
            scope: CoroutineScope,
        ): PiperSpeech = PiperSpeech(OkHttp.create(), baseUrl, player, scope)
    }
}
