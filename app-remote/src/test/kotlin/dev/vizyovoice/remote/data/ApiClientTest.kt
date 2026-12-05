package dev.vizyovoice.remote.data

import dev.vizyovoice.contracts.Api
import dev.vizyovoice.contracts.AppDto
import dev.vizyovoice.contracts.CommandDto
import dev.vizyovoice.contracts.ErrorDto
import dev.vizyovoice.contracts.FeedbackDto
import dev.vizyovoice.contracts.MacroDto
import dev.vizyovoice.contracts.MediaActionDto
import dev.vizyovoice.contracts.PairRequest
import dev.vizyovoice.contracts.PairResponse
import dev.vizyovoice.contracts.StatusDto
import dev.vizyovoice.contracts.UtteranceRequest
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.KSerializer
import org.junit.jupiter.api.Test
import java.io.IOException

class ApiClientTest {
    private val address = ProjectorAddress("192.168.1.50", 8765)
    private val token = "a".repeat(64)
    private val requests = mutableListOf<HttpRequestData>()

    private fun client(
        pairing: Pairing? = Pairing(address, token),
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ): ApiClient {
        val engine =
            MockEngine { request ->
                requests += request
                handler(request)
            }
        return ApiClient(ApiClient.createHttpClient(engine)) { pairing }
    }

    private fun <T> MockRequestHandleScope.json(
        serializer: KSerializer<T>,
        value: T,
        status: HttpStatusCode = HttpStatusCode.OK,
    ): HttpResponseData =
        respond(
            content = Api.json.encodeToString(serializer, value),
            status = status,
            headers = headersOf(HttpHeaders.ContentType, "application/json"),
        )

    private fun MockRequestHandleScope.error(
        status: HttpStatusCode,
        code: String,
        message: String,
    ): HttpResponseData = json(ErrorDto.serializer(), ErrorDto(code, message), status)

    private suspend fun HttpRequestData.bodyText(): String = body.toByteArray().decodeToString()

    private val okFeedback = FeedbackDto(success = true, message = "Volume 30 %", offline = true)

    // --- Pairing ---

    @Test
    fun `pair posts the pin and device name without a token and returns the token`() =
        runTest {
            val api = client(pairing = null) { json(PairResponse.serializer(), PairResponse(token)) }

            api.pair(address, "123456", "Pixel 8") shouldBe ApiResult.Success(token)

            val request = requests.single()
            request.method shouldBe HttpMethod.Post
            request.url.toString() shouldBe "http://192.168.1.50:8765/v1/pair"
            request.headers[HttpHeaders.Authorization].shouldBeNull()
            Api.json.decodeFromString(PairRequest.serializer(), request.bodyText()) shouldBe PairRequest("123456", "Pixel 8")
        }

    @Test
    fun `pair maps 401 to an invalid pin with the server message`() =
        runTest {
            val api = client { error(HttpStatusCode.Unauthorized, "invalid_pin", "Code incorrect.") }
            api.pair(address, "000000", "x") shouldBe ApiResult.Failure(ApiError.InvalidPin("Code incorrect."))
        }

    @Test
    fun `pair maps 409 to a pairing conflict with code and message`() =
        runTest {
            val api = client { error(HttpStatusCode.Conflict, "pin_expired", "Le code a expiré.") }
            api.pair(address, "123456", "x") shouldBe
                ApiResult.Failure(ApiError.PairingConflict("pin_expired", "Le code a expiré."))
        }

    @Test
    fun `pair maps 403 and 429`() =
        runTest {
            client { error(HttpStatusCode.Forbidden, "forbidden_network", "Accès réservé au réseau local.") }
                .pair(address, "123456", "x") shouldBe ApiResult.Failure(ApiError.Forbidden("Accès réservé au réseau local."))
            client { error(HttpStatusCode.TooManyRequests, "rate_limited", "Trop de requêtes.") }
                .pair(address, "123456", "x") shouldBe ApiResult.Failure(ApiError.RateLimited)
        }

    // --- Authenticated routes ---

    @Test
    fun `utterance sends the bearer token and the text`() =
        runTest {
            val api = client { json(FeedbackDto.serializer(), okFeedback) }

            api.sendUtterance("mets le son à 30") shouldBe ApiResult.Success(okFeedback)

            val request = requests.single()
            request.url.encodedPath shouldBe Api.UTTERANCES
            request.headers[HttpHeaders.Authorization] shouldBe "Bearer $token"
            Api.json.decodeFromString(UtteranceRequest.serializer(), request.bodyText()).text shouldBe "mets le son à 30"
        }

    @Test
    fun `command 422 still returns the refusal feedback`() =
        runTest {
            val refused = FeedbackDto(success = false, message = "Volume hors limites", errorCode = "volume_out_of_range")
            val api = client { json(FeedbackDto.serializer(), refused, HttpStatusCode.UnprocessableEntity) }

            api.sendCommand(CommandDto.SetVolume(140)) shouldBe ApiResult.Success(refused)
        }

    @Test
    fun `command body is polymorphic on type`() =
        runTest {
            val api = client { json(FeedbackDto.serializer(), okFeedback) }
            api.sendCommand(CommandDto.Media(MediaActionDto.PAUSE))
            requests.single().bodyText() shouldBe """{"command":{"type":"media","action":"PAUSE"}}"""
        }

    @Test
    fun `a message for the screen is posted as JSON with the token`() =
        runTest {
            val api = client { json(FeedbackDto.serializer(), okFeedback) }
            api.sendMessage("Papa", "À table") shouldBe ApiResult.Success(okFeedback)
            val request = requests.single()
            request.url.encodedPath shouldBe Api.DISPLAY_MESSAGE
            request.headers[HttpHeaders.Authorization] shouldBe "Bearer $token"
            request.bodyText() shouldBe """{"from":"Papa","text":"À table"}"""
        }

    @Test
    fun `a photo is posted raw with the sender and caption in the query, a refusal still decodes`() =
        runTest {
            val refused = FeedbackDto(false, "Ce fichier n'est pas une photo JPEG, PNG ou WebP.", errorCode = "photo_invalid")
            val api = client { json(FeedbackDto.serializer(), refused, HttpStatusCode.UnprocessableEntity) }
            api.sendPhoto("Sarah", "La plage", byteArrayOf(1, 2, 3)) shouldBe ApiResult.Success(refused)
            val request = requests.single()
            request.url.encodedPath shouldBe Api.DISPLAY_PHOTO
            request.url.parameters["from"] shouldBe "Sarah"
            request.url.parameters["caption"] shouldBe "La plage"
            request.body.contentType.toString() shouldBe "image/jpeg"
            request.body.toByteArray().toList() shouldBe listOf<Byte>(1, 2, 3)
            api.sendPhoto("Sarah", null, byteArrayOf(1))
            requests
                .last()
                .url.parameters
                .contains("caption") shouldBe false
        }

    @Test
    fun `status is decoded`() =
        runTest {
            val status = StatusDto("0.1.0", 40, listOf(AppDto.YOUTUBE), aiOnline = false)
            val api = client { json(StatusDto.serializer(), status) }
            api.status() shouldBe ApiResult.Success(status)
            requests.single().method shouldBe HttpMethod.Get
        }

    @Test
    fun `macros list is decoded`() =
        runTest {
            val macros = listOf(MacroDto("mode film", listOf(CommandDto.SetVolume(35), CommandDto.LaunchApp(AppDto.NETFLIX))))
            val api = client { json(kotlinx.serialization.builtins.ListSerializer(MacroDto.serializer()), macros) }
            api.macros() shouldBe ApiResult.Success(macros)
        }

    @Test
    fun `saving a macro refused by the domain returns the error message`() =
        runTest {
            val api = client { error(HttpStatusCode.UnprocessableEntity, "macro_too_long", "Une macro contient entre 1 et 10 actions.") }
            api.saveMacro(MacroDto("x", emptyList())) shouldBe
                ApiResult.Failure(ApiError.Rejected("Une macro contient entre 1 et 10 actions."))
        }

    @Test
    fun `saving a macro returns the created macro`() =
        runTest {
            val macro = MacroDto("mode film", listOf(CommandDto.SetVolume(35)))
            val api = client { json(MacroDto.serializer(), macro, HttpStatusCode.Created) }
            api.saveMacro(macro) shouldBe ApiResult.Success(macro)
        }

    @Test
    fun `deleting a macro encodes its name in the path`() =
        runTest {
            val api = client { respond("", HttpStatusCode.NoContent) }

            api.deleteMacro("mode film/2") shouldBe ApiResult.Success(Unit)

            val request = requests.single()
            request.method shouldBe HttpMethod.Delete
            request.url.encodedPath shouldBe "/v1/macros/mode%20film%2F2"
        }

    @Test
    fun `deleting an unknown macro maps 404`() =
        runTest {
            val api = client { error(HttpStatusCode.NotFound, "macro_not_found", "Macro inconnue.") }
            api.deleteMacro("x") shouldBe ApiResult.Failure(ApiError.NotFound("Macro inconnue."))
        }

    @Test
    fun `401 on an authenticated route means unauthorized`() =
        runTest {
            val api = client { error(HttpStatusCode.Unauthorized, "unauthorized", "Téléphone non appairé.") }
            api.status() shouldBe ApiResult.Failure(ApiError.Unauthorized)
        }

    @Test
    fun `429 means rate limited`() =
        runTest {
            val api = client { error(HttpStatusCode.TooManyRequests, "rate_limited", "Trop de requêtes.") }
            api.sendCommand(CommandDto.Media(MediaActionDto.PLAY)) shouldBe ApiResult.Failure(ApiError.RateLimited)
        }

    @Test
    fun `unknown status without json body is unexpected`() =
        runTest {
            val api = client { respond("boom", HttpStatusCode.InternalServerError) }
            api.status() shouldBe ApiResult.Failure(ApiError.Unexpected(500))
        }

    @Test
    fun `an unreadable success body is unexpected`() =
        runTest {
            val api = client { respond("not json", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json")) }
            api.status().shouldBeInstanceOf<ApiResult.Failure>().error shouldBe ApiError.Unexpected(null)
        }

    @Test
    fun `connection failures and timeouts mean unreachable`() =
        runTest {
            client { throw IOException("Connection refused") }.status() shouldBe ApiResult.Failure(ApiError.Unreachable)
            client { throw ConnectTimeoutException("timeout") }.sendUtterance("x") shouldBe ApiResult.Failure(ApiError.Unreachable)
        }

    @Test
    fun `without pairing no request is made`() =
        runTest {
            val api = client(pairing = null) { error(HttpStatusCode.InternalServerError, "x", "x") }
            api.status() shouldBe ApiResult.Failure(ApiError.NotPaired)
            requests.shouldBeEmpty()
        }
}
