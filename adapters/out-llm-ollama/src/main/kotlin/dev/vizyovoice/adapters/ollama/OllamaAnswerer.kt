package dev.vizyovoice.adapters.ollama

import dev.vizyovoice.domain.port.outbound.AnswerPort
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Short answers to general questions from the same local model as the commands (`/api/chat`, no tools). The model is
 * told to answer in two sentences for a family and to say [AnswerPort.UNKNOWN] rather than guess; any failure gives
 * null, and the domain says the assistant is unavailable.
 */
class OllamaAnswerer(
    engine: HttpClientEngine,
    private val config: suspend () -> OllamaConfig,
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
) : AnswerPort {
    private val client = HttpClient(engine) { expectSuccess = false }
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun answer(question: String): String? =
        try {
            withTimeout(timeoutMillis) { ask(config(), question) }
        } catch (_: TimeoutCancellationException) {
            null
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        } catch (
            @Suppress("TooGenericExceptionCaught") _: Exception,
        ) {
            // e.g. a malformed URL typed in the settings: no answer, never a crash.
            null
        }

    private suspend fun ask(
        config: OllamaConfig,
        question: String,
    ): String? {
        val response =
            client.post("${config.baseUrl.trimEnd('/')}/api/chat") {
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(JsonObject.serializer(), request(config.model, question)))
            }
        if (!response.status.isSuccess()) return null
        val message = json.parseToJsonElement(response.bodyAsText()).jsonObject["message"]?.jsonObject
        val content = (message?.get("content") as? JsonPrimitive)?.contentOrNull ?: return null
        return if (AnswerPort.UNKNOWN in content) AnswerPort.UNKNOWN else clean(content)
    }

    private fun request(
        model: String,
        question: String,
    ) = buildJsonObject {
        put("model", model)
        put("stream", false)
        put("think", false)
        put("keep_alive", KEEP_ALIVE)
        putJsonObject("options") {
            put("temperature", TEMPERATURE)
            put("num_predict", MAX_TOKENS)
        }
        put(
            "messages",
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("role", "system")
                        put("content", SYSTEM_PROMPT)
                    },
                )
                add(
                    buildJsonObject {
                        put("role", "user")
                        put("content", question)
                    },
                )
            },
        )
    }

    companion object {
        const val DEFAULT_TIMEOUT_MILLIS = 12_000L
        private const val KEEP_ALIVE = "30m"
        private const val TEMPERATURE = 0.3
        private const val MAX_TOKENS = 160
        val SYSTEM_PROMPT =
            "Tu réponds à voix haute à une famille, en français simple, en deux phrases courtes au plus, sans liste ni " +
                "mise en forme. Si tu n'es pas sûr de la réponse, ou si elle dépend de l'actualité ou de la date, " +
                "réponds seulement ${AnswerPort.UNKNOWN}. Ne donne jamais d'avis religieux ni médical."

        /** Markdown the speech would read aloud ("**", "#", "-"), removed; lines joined. */
        internal fun clean(text: String): String =
            text
                .replace(Regex("[*#`]+"), "")
                .lines()
                .map { it.trim().removePrefix("- ").trim() }
                .filter(String::isNotEmpty)
                .joinToString(" ")

        fun create(config: suspend () -> OllamaConfig): OllamaAnswerer = OllamaAnswerer(OkHttp.create(), config)
    }
}
