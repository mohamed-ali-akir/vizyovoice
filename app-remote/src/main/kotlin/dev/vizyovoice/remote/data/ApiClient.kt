package dev.vizyovoice.remote.data

import dev.vizyovoice.contracts.Api
import dev.vizyovoice.contracts.CommandDto
import dev.vizyovoice.contracts.CommandRequest
import dev.vizyovoice.contracts.DisplayMessageRequest
import dev.vizyovoice.contracts.ErrorDto
import dev.vizyovoice.contracts.FeedbackDto
import dev.vizyovoice.contracts.KidModeDto
import dev.vizyovoice.contracts.MacroDto
import dev.vizyovoice.contracts.PairRequest
import dev.vizyovoice.contracts.PairResponse
import dev.vizyovoice.contracts.PrayerAlertsDto
import dev.vizyovoice.contracts.RoutineDto
import dev.vizyovoice.contracts.StatusDto
import dev.vizyovoice.contracts.UtteranceRequest
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.timeout
import io.ktor.client.plugins.websocket.WebSocketException
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.serialization.ContentConvertException
import io.ktor.serialization.kotlinx.json.json
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Pairing route: the only call made without a token. */
interface PairingApi {
    /** Exchanges the PIN shown on the projector for a bearer token. */
    suspend fun pair(
        address: ProjectorAddress,
        pin: String,
        deviceName: String,
    ): ApiResult<String>
}

/** Settings of the household kept by the projector: prayer alerts and kid mode. */
interface HouseholdApi {
    /** Kid mode settings and today's screen time. */
    suspend fun kidMode(): ApiResult<KidModeDto>

    /** Replaces the kid mode settings; the answer holds today's screen time too. */
    suspend fun saveKidMode(mode: KidModeDto): ApiResult<KidModeDto>

    /** Alert mode of every prayer ("FAJR" to "DISCREET"…). */
    suspend fun prayerAlerts(): ApiResult<PrayerAlertsDto>

    /** Changes one prayer's alert; the answer holds every prayer. */
    suspend fun savePrayerAlert(
        prayer: String,
        mode: String,
    ): ApiResult<PrayerAlertsDto>
}

/** Authenticated routes. The credentials are read from the [PairingProvider] at each call. */
interface ProjectorApi : HouseholdApi {
    /** Free sentence (AI then rules). The server always answers 200 with a feedback. */
    suspend fun sendUtterance(text: String): ApiResult<FeedbackDto>

    /** Direct command without AI. A 422 still carries a [FeedbackDto] (success = false). */
    suspend fun sendCommand(command: CommandDto): ApiResult<FeedbackDto>

    suspend fun status(): ApiResult<StatusDto>

    suspend fun macros(): ApiResult<List<MacroDto>>

    suspend fun saveMacro(macro: MacroDto): ApiResult<MacroDto>

    suspend fun deleteMacro(name: String): ApiResult<Unit>

    suspend fun routines(): ApiResult<List<RoutineDto>>

    suspend fun saveRoutine(routine: RoutineDto): ApiResult<RoutineDto>

    suspend fun deleteRoutine(name: String): ApiResult<Unit>

    /** A message shown full screen and said aloud. A 422 (refused) still carries a [FeedbackDto]. */
    suspend fun sendMessage(
        from: String,
        text: String,
    ): ApiResult<FeedbackDto>

    /** A JPEG shown full screen. A 422 (refused) still carries a [FeedbackDto]. */
    suspend fun sendPhoto(
        from: String,
        caption: String?,
        jpeg: ByteArray,
    ): ApiResult<FeedbackDto>

    /**
     * Live feedbacks pushed by the projector (WebSocket). The flow completes when the
     * connection ends, whatever the reason: the caller decides when to reconnect.
     */
    fun events(): Flow<FeedbackDto>
}

/**
 * Ktor client for VizyoHub. No logging plugin is installed on purpose: the bearer token
 * must never reach a log.
 */
class ApiClient(
    private val http: HttpClient,
    private val pairingProvider: PairingProvider,
) : PairingApi,
    ProjectorApi {
    override suspend fun pair(
        address: ProjectorAddress,
        pin: String,
        deviceName: String,
    ): ApiResult<String> =
        guarded {
            val response =
                http.post(address.baseUrl + Api.PAIR) {
                    contentType(ContentType.Application.Json)
                    setBody(PairRequest(pin = pin, deviceName = deviceName))
                }
            when {
                response.status == HttpStatusCode.OK -> {
                    ApiResult.Success(response.body<PairResponse>().token)
                }

                response.status == HttpStatusCode.Unauthorized -> {
                    ApiResult.Failure(ApiError.InvalidPin(errorBody(response)?.message))
                }

                response.status == HttpStatusCode.Conflict -> {
                    val error = errorBody(response)
                    ApiResult.Failure(ApiError.PairingConflict(error?.code, error?.message))
                }

                else -> {
                    ApiResult.Failure(failureOf(response))
                }
            }
        }

    override suspend fun sendUtterance(text: String): ApiResult<FeedbackDto> =
        authorized { pairing ->
            val response =
                http.post(pairing.address.baseUrl + Api.UTTERANCES) {
                    bearerAuth(pairing.token)
                    contentType(ContentType.Application.Json)
                    setBody(UtteranceRequest(text))
                }
            if (response.status == HttpStatusCode.OK) ApiResult.Success(response.body()) else ApiResult.Failure(failureOf(response))
        }

    override suspend fun sendCommand(command: CommandDto): ApiResult<FeedbackDto> =
        authorized { pairing ->
            val response =
                http.post(pairing.address.baseUrl + Api.COMMANDS) {
                    bearerAuth(pairing.token)
                    contentType(ContentType.Application.Json)
                    setBody(CommandRequest(command))
                }
            when (response.status) {
                HttpStatusCode.OK, HttpStatusCode.UnprocessableEntity -> ApiResult.Success(response.body())
                else -> ApiResult.Failure(failureOf(response))
            }
        }

    override suspend fun sendMessage(
        from: String,
        text: String,
    ): ApiResult<FeedbackDto> =
        authorized { pairing ->
            http
                .post(pairing.address.baseUrl + Api.DISPLAY_MESSAGE) {
                    bearerAuth(pairing.token)
                    contentType(ContentType.Application.Json)
                    setBody(DisplayMessageRequest(from, text))
                }.feedbackOrFailure()
        }

    override suspend fun sendPhoto(
        from: String,
        caption: String?,
        jpeg: ByteArray,
    ): ApiResult<FeedbackDto> =
        authorized { pairing ->
            http
                .post(pairing.address.baseUrl + Api.DISPLAY_PHOTO) {
                    bearerAuth(pairing.token)
                    parameter("from", from)
                    caption?.let { parameter("caption", it) }
                    contentType(ContentType.Image.JPEG)
                    setBody(jpeg)
                    // Up to 3 MB over Wi-Fi: more room than a sentence.
                    timeout {
                        requestTimeoutMillis = UPLOAD_TIMEOUT_MS
                        socketTimeoutMillis = UPLOAD_TIMEOUT_MS
                    }
                }.feedbackOrFailure()
        }

    override suspend fun status(): ApiResult<StatusDto> =
        authorized { pairing ->
            val response = http.get(pairing.address.baseUrl + Api.STATUS) { bearerAuth(pairing.token) }
            if (response.status == HttpStatusCode.OK) ApiResult.Success(response.body()) else ApiResult.Failure(failureOf(response))
        }

    override suspend fun macros(): ApiResult<List<MacroDto>> =
        authorized { pairing ->
            val response = http.get(pairing.address.baseUrl + Api.MACROS) { bearerAuth(pairing.token) }
            if (response.status == HttpStatusCode.OK) ApiResult.Success(response.body()) else ApiResult.Failure(failureOf(response))
        }

    override suspend fun saveMacro(macro: MacroDto): ApiResult<MacroDto> =
        authorized { pairing ->
            val response =
                http.post(pairing.address.baseUrl + Api.MACROS) {
                    bearerAuth(pairing.token)
                    contentType(ContentType.Application.Json)
                    setBody(macro)
                }
            when (response.status) {
                HttpStatusCode.OK, HttpStatusCode.Created -> ApiResult.Success(response.body())
                else -> ApiResult.Failure(failureOf(response))
            }
        }

    override suspend fun deleteMacro(name: String): ApiResult<Unit> =
        authorized { pairing ->
            val response =
                http.delete(pairing.address.baseUrl + Api.MACROS + "/" + name.encodeURLPathPart()) {
                    bearerAuth(pairing.token)
                }
            if (response.status.value in SUCCESS_RANGE) ApiResult.Success(Unit) else ApiResult.Failure(failureOf(response))
        }

    override suspend fun routines(): ApiResult<List<RoutineDto>> =
        authorized { pairing ->
            val response = http.get(pairing.address.baseUrl + Api.ROUTINES) { bearerAuth(pairing.token) }
            if (response.status == HttpStatusCode.OK) ApiResult.Success(response.body()) else ApiResult.Failure(failureOf(response))
        }

    override suspend fun saveRoutine(routine: RoutineDto): ApiResult<RoutineDto> =
        authorized { pairing ->
            val response =
                http.post(pairing.address.baseUrl + Api.ROUTINES) {
                    bearerAuth(pairing.token)
                    contentType(ContentType.Application.Json)
                    setBody(routine)
                }
            when (response.status) {
                HttpStatusCode.OK, HttpStatusCode.Created -> ApiResult.Success(response.body())
                else -> ApiResult.Failure(failureOf(response))
            }
        }

    override suspend fun deleteRoutine(name: String): ApiResult<Unit> =
        authorized { pairing ->
            val response =
                http.delete(pairing.address.baseUrl + Api.ROUTINES + "/" + name.encodeURLPathPart()) {
                    bearerAuth(pairing.token)
                }
            if (response.status.value in SUCCESS_RANGE) ApiResult.Success(Unit) else ApiResult.Failure(failureOf(response))
        }

    override suspend fun kidMode(): ApiResult<KidModeDto> =
        authorized { pairing ->
            val response = http.get(pairing.address.baseUrl + Api.KID_MODE) { bearerAuth(pairing.token) }
            if (response.status == HttpStatusCode.OK) ApiResult.Success(response.body()) else ApiResult.Failure(failureOf(response))
        }

    override suspend fun saveKidMode(mode: KidModeDto): ApiResult<KidModeDto> =
        authorized { pairing ->
            val response =
                http.put(pairing.address.baseUrl + Api.KID_MODE) {
                    bearerAuth(pairing.token)
                    contentType(ContentType.Application.Json)
                    setBody(mode)
                }
            if (response.status == HttpStatusCode.OK) ApiResult.Success(response.body()) else ApiResult.Failure(failureOf(response))
        }

    override suspend fun prayerAlerts(): ApiResult<PrayerAlertsDto> =
        authorized { pairing ->
            val response = http.get(pairing.address.baseUrl + Api.PRAYER_ALERTS) { bearerAuth(pairing.token) }
            if (response.status == HttpStatusCode.OK) ApiResult.Success(response.body()) else ApiResult.Failure(failureOf(response))
        }

    override suspend fun savePrayerAlert(
        prayer: String,
        mode: String,
    ): ApiResult<PrayerAlertsDto> =
        authorized { pairing ->
            val response =
                http.put(pairing.address.baseUrl + Api.PRAYER_ALERTS) {
                    bearerAuth(pairing.token)
                    contentType(ContentType.Application.Json)
                    setBody(PrayerAlertsDto(mapOf(prayer to mode)))
                }
            if (response.status == HttpStatusCode.OK) ApiResult.Success(response.body()) else ApiResult.Failure(failureOf(response))
        }

    override fun events(): Flow<FeedbackDto> =
        channelFlow {
            val pairing = pairingProvider.current() ?: return@channelFlow
            try {
                http.webSocket(
                    urlString = pairing.address.webSocketUrl + Api.EVENTS,
                    request = {
                        bearerAuth(pairing.token)
                        // The stream stays open while the screen is visible: no request/socket timeout.
                        timeout {
                            requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                            socketTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                        }
                    },
                ) {
                    for (frame in incoming) {
                        if (frame is Frame.Text) forwardFeedback(frame.readText())
                    }
                }
            } catch (_: IOException) {
                // Connection lost or refused: the flow completes, the caller reconnects.
            } catch (_: WebSocketException) {
                // Handshake refused (e.g. 401): same as above, the status poll detects the 401.
            }
        }

    private suspend fun <T> authorized(block: suspend (Pairing) -> ApiResult<T>): ApiResult<T> {
        val pairing = pairingProvider.current() ?: return ApiResult.Failure(ApiError.NotPaired)
        return guarded { block(pairing) }
    }

    companion object {
        /** Short connection timeout: on a LAN, no answer in 4 s means the projector is off or unreachable. */
        const val CONNECT_TIMEOUT_MS = 4_000L

        /** An utterance may wait for the local LLM (2.5 s budget) then execute: a little more room. */
        const val REQUEST_TIMEOUT_MS = 8_000L

        /** A photo for the big screen. */
        const val UPLOAD_TIMEOUT_MS = 30_000L

        private const val PING_INTERVAL_S = 15L
        private val SUCCESS_RANGE = 200..299

        /** Production client (OkHttp engine). */
        fun createHttpClient(): HttpClient =
            HttpClient(OkHttp) {
                engine { config { pingInterval(PING_INTERVAL_S, TimeUnit.SECONDS) } }
                vizyoDefaults()
            }

        /** Same configuration on any engine (tests use a MockEngine). */
        fun createHttpClient(engine: HttpClientEngine): HttpClient = HttpClient(engine) { vizyoDefaults() }

        private fun HttpClientConfig<*>.vizyoDefaults() {
            expectSuccess = false
            install(ContentNegotiation) { json(Api.clientJson) }
            install(WebSockets)
            install(HttpTimeout) {
                connectTimeoutMillis = CONNECT_TIMEOUT_MS
                requestTimeoutMillis = REQUEST_TIMEOUT_MS
                socketTimeoutMillis = REQUEST_TIMEOUT_MS
            }
        }
    }
}

/** Stateless helpers, kept out of [ApiClient] so the class stays about its routes. */
private suspend fun HttpResponse.feedbackOrFailure(): ApiResult<FeedbackDto> =
    when (status) {
        HttpStatusCode.OK, HttpStatusCode.UnprocessableEntity -> ApiResult.Success(body())
        else -> ApiResult.Failure(failureOf(this))
    }

private suspend fun failureOf(response: HttpResponse): ApiError {
    val message = errorBody(response)?.message
    return when (response.status) {
        HttpStatusCode.Unauthorized -> ApiError.Unauthorized
        HttpStatusCode.Forbidden -> ApiError.Forbidden(message)
        HttpStatusCode.NotFound -> ApiError.NotFound(message)
        HttpStatusCode.UnprocessableEntity -> ApiError.Rejected(message)
        HttpStatusCode.TooManyRequests -> ApiError.RateLimited
        else -> ApiError.Unexpected(response.status.value)
    }
}

/** Reads an [ErrorDto] whatever the content type; null when the body is not one. */
private suspend fun errorBody(response: HttpResponse): ErrorDto? =
    try {
        Api.clientJson.decodeFromString(ErrorDto.serializer(), response.bodyAsText())
    } catch (_: SerializationException) {
        null
    }

private suspend fun ProducerScope<FeedbackDto>.forwardFeedback(text: String) {
    val feedback =
        try {
            Api.clientJson.decodeFromString(FeedbackDto.serializer(), text)
        } catch (_: SerializationException) {
            null // Unknown event shape (newer server): ignored.
        }
    if (feedback != null) send(feedback)
}

private suspend fun <T> guarded(block: suspend () -> ApiResult<T>): ApiResult<T> =
    try {
        block()
    } catch (_: IOException) {
        // Timeouts (HttpRequestTimeoutException, ConnectTimeoutException), refused connections, no route…
        ApiResult.Failure(ApiError.Unreachable)
    } catch (_: ContentConvertException) {
        ApiResult.Failure(ApiError.Unexpected(null))
    } catch (_: SerializationException) {
        ApiResult.Failure(ApiError.Unexpected(null))
    }
