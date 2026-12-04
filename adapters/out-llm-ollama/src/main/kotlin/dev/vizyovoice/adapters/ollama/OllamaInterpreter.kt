package dev.vizyovoice.adapters.ollama

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.port.outbound.Interpretation
import dev.vizyovoice.domain.port.outbound.InterpreterPort
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/** Where Ollama runs and which model to use; read on every call so settings changes apply at once. */
data class OllamaConfig(
    val baseUrl: String,
    val model: String,
)

/**
 * LLM interpreter: Ollama `/api/chat` with tools. Any timeout (2.5 s), transport error, invalid JSON or
 * unknown tool yields [Interpretation.Unavailable], so the domain falls back on the rules interpreter.
 */
class OllamaInterpreter(
    engine: HttpClientEngine,
    private val config: suspend () -> OllamaConfig,
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
) : InterpreterPort {
    private val client = HttpClient(engine) { expectSuccess = false }
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun interpret(
        text: String,
        available: AvailableActions,
    ): Interpretation =
        try {
            withTimeout(timeoutMillis) { ask(config(), text, available) }
        } catch (_: TimeoutCancellationException) {
            Interpretation.Unavailable("timeout")
        } catch (e: IOException) {
            Interpretation.Unavailable("network: ${e.javaClass.simpleName}")
        } catch (_: SerializationException) {
            Interpretation.Unavailable("invalid json")
        } catch (_: IllegalArgumentException) {
            Interpretation.Unavailable("invalid response")
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            // e.g. a malformed URL typed in the settings: never let the hub crash, fall back to the rules.
            Interpretation.Unavailable("error: ${e.javaClass.simpleName}")
        }

    override suspend fun isOnline(): Boolean =
        probe {
            withTimeout(PROBE_TIMEOUT_MILLIS) { client.get("${config().baseUrl.trimEnd('/')}/api/tags").status.isSuccess() }
        }

    /**
     * Loads the model into memory (first load takes several seconds, far above the 2.5 s budget), then keeps
     * it loaded for [KEEP_ALIVE]. Called when the hub starts and when the settings change.
     */
    suspend fun warmUp(): Boolean =
        probe {
            withTimeout(WARM_UP_TIMEOUT_MILLIS) {
                val config = config()
                client
                    .post("${config.baseUrl.trimEnd('/')}/api/generate") {
                        contentType(ContentType.Application.Json)
                        setBody(
                            json.encodeToString(
                                JsonObject.serializer(),
                                buildJsonObject {
                                    put("model", config.model)
                                    put("keep_alive", KEEP_ALIVE)
                                },
                            ),
                        )
                    }.status
                    .isSuccess()
            }
        }

    /** Runs a best-effort probe: any failure (timeout, network, malformed URL…) means "not available". */
    private suspend inline fun probe(block: () -> Boolean): Boolean =
        try {
            block()
        } catch (_: TimeoutCancellationException) {
            false
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") _: Exception,
        ) {
            false
        }

    private suspend fun ask(
        config: OllamaConfig,
        text: String,
        available: AvailableActions,
    ): Interpretation {
        val response =
            client.post("${config.baseUrl.trimEnd('/')}/api/chat") {
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(JsonObject.serializer(), request(config.model, text, available)))
            }
        if (!response.status.isSuccess()) return Interpretation.Unavailable("http ${response.status.value}")
        return parseAnswer(response.bodyAsText())
    }

    /** Ollama answer → interpretation. No tool call = off-topic; any unusable call = unavailable (fallback). */
    internal fun parseAnswer(body: String): Interpretation {
        val message = json.parseToJsonElement(body).jsonObject["message"]?.jsonObject
        val calls = (message?.get("tool_calls") as? JsonArray).orEmpty()
        if (calls.isEmpty()) return Interpretation.NotUnderstood()
        val commands =
            calls.map { call ->
                val function = call.jsonObject["function"]?.jsonObject
                val name = (function?.get("name") as? JsonPrimitive)?.contentOrNull.orEmpty()
                function?.let { OllamaTools.toCommand(name, arguments(it)) }
                    ?: return Interpretation.Unavailable("unknown tool or bad arguments: $name")
            }
        return Interpretation.Understood(commands)
    }

    /** Arguments come as a JSON object, or sometimes as a JSON-encoded string. */
    private fun arguments(function: JsonObject): JsonObject =
        when (val args = function["arguments"]) {
            is JsonObject -> args
            is JsonPrimitive -> json.parseToJsonElement(args.content).jsonObject
            else -> JsonObject(emptyMap())
        }

    private fun request(
        model: String,
        text: String,
        available: AvailableActions,
    ): JsonObject =
        buildJsonObject {
            put("model", model)
            put("stream", false)
            // Reasoning models (qwen3.x) would otherwise "think" for seconds before calling a tool.
            put("think", false)
            put("keep_alive", KEEP_ALIVE)
            putJsonObject("options") { put("temperature", 0) }
            put(
                "messages",
                buildJsonArray {
                    add(message("system", systemPrompt(available)))
                    add(message("user", text))
                },
            )
            put("tools", OllamaTools.definitions(available))
        }

    private fun message(
        role: String,
        content: String,
    ) = buildJsonObject {
        put("role", role)
        put("content", content)
    }

    companion object {
        const val DEFAULT_TIMEOUT_MILLIS = 2_500L
        private const val PROBE_TIMEOUT_MILLIS = 1_000L
        private const val WARM_UP_TIMEOUT_MILLIS = 60_000L
        private const val KEEP_ALIVE = "30m"
        const val SYSTEM_PROMPT =
            "Tu pilotes un vidéoprojecteur. Utilise uniquement les outils fournis. " +
                "Si la demande est hors sujet, n'appelle aucun outil."

        internal fun systemPrompt(available: AvailableActions): String {
            val apps =
                available.installedApps
                    .sortedBy { it.ordinal }
                    .joinToString { it.label }
                    .ifEmpty { "aucune" }
            val macros =
                available.macroNames
                    .sorted()
                    .joinToString()
                    .ifEmpty { "aucune" }
            return "$SYSTEM_PROMPT Une phrase peut demander plusieurs actions : appelle un outil par action, dans l'ordre. " +
                "Applications installées : $apps. Macros : $macros."
        }

        /** Production factory (OkHttp engine). */
        fun create(config: suspend () -> OllamaConfig): OllamaInterpreter = OllamaInterpreter(OkHttp.create(), config)
    }
}
