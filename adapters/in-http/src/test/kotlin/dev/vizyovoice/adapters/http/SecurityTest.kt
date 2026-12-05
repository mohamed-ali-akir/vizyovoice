package dev.vizyovoice.adapters.http

import dev.vizyovoice.contracts.Api
import dev.vizyovoice.contracts.ErrorDto
import dev.vizyovoice.contracts.PairRequest
import dev.vizyovoice.contracts.PairResponse
import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.model.PairedDevice
import dev.vizyovoice.domain.port.outbound.Clock
import dev.vizyovoice.domain.port.outbound.StoragePort
import dev.vizyovoice.domain.service.PairDeviceService
import dev.vizyovoice.domain.service.SecureSecretGenerator
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldMatch
import io.kotest.matchers.string.shouldNotContain
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.writeStringUtf8
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayOutputStream
import java.io.PrintStream

private class MemoryStorage : StoragePort {
    val devices = mutableListOf<PairedDevice>()

    override suspend fun macros(): List<Macro> = emptyList()

    override suspend fun saveMacro(macro: Macro) = Unit

    override suspend fun deleteMacro(name: String) = false

    override suspend fun routines(): List<dev.vizyovoice.domain.model.Routine> = emptyList()

    override suspend fun saveRoutine(routine: dev.vizyovoice.domain.model.Routine) = Unit

    override suspend fun deleteRoutine(name: String) = false

    override suspend fun prayerAlerts() =
        dev.vizyovoice.domain.model
            .PrayerAlerts()

    override suspend fun savePrayerAlerts(alerts: dev.vizyovoice.domain.model.PrayerAlerts) = Unit

    override suspend fun pairedDevices(): List<PairedDevice> = devices.toList()

    override suspend fun savePairedDevice(device: PairedDevice) {
        devices += device
    }
}

class SecurityTest {
    private val clock =
        object : Clock {
            var now = 0L

            override fun nowMillis() = now
        }
    private val pairing = PairDeviceService(MemoryStorage(), clock, SecureSecretGenerator())
    private val fakes = FakeUseCases()

    private fun secured(
        security: HttpSecurity = HttpSecurity.standard(pairing),
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        val deps = fakes.dependencies()
        application {
            vizyoModule(
                HttpDependencies(
                    deps.handleUtterance,
                    deps.executeCommand,
                    deps.manageMacros,
                    deps.getStatus,
                    deps.observeFeedback,
                    pairing,
                    deps.household,
                ),
                security,
            )
        }
        block()
    }

    private suspend fun HttpClient.pair(
        pin: String,
        name: String = "Pixel",
    ) = post(Api.PAIR) {
        contentType(ContentType.Application.Json)
        setBody(PairRequest(pin, name))
    }

    @Test
    fun `full pairing flow then bearer access`() =
        secured {
            val client = jsonClient()
            val pin = runBlocking { pairing.startPairing().pin }

            val paired = client.pair(pin)
            paired.status shouldBe HttpStatusCode.OK
            val token = paired.body<PairResponse>().token
            token shouldMatch Regex("[0-9a-f]{64}")

            client.get(Api.STATUS) { bearerAuth(token) }.status shouldBe HttpStatusCode.OK
            client.get(Api.STATUS) { header(HttpHeaders.Authorization, "bearer $token") }.status shouldBe HttpStatusCode.OK
        }

    @Test
    fun `missing or unknown token is 401 with a French message`() =
        secured {
            val client = jsonClient()
            val anonymous = client.get(Api.STATUS)
            anonymous.status shouldBe HttpStatusCode.Unauthorized
            anonymous.headers[HttpHeaders.WWWAuthenticate] shouldBe "Bearer"
            anonymous.body<ErrorDto>().code shouldBe "unauthorized"
            client.get(Api.STATUS) { bearerAuth("f".repeat(64)) }.status shouldBe HttpStatusCode.Unauthorized
            client.get(Api.STATUS) { header(HttpHeaders.Authorization, "Basic abc") }.status shouldBe HttpStatusCode.Unauthorized
            client.post(Api.UTTERANCES) { bearerAuth("nope") }.status shouldBe HttpStatusCode.Unauthorized
        }

    @Test
    fun `WebSocket events also require the token`() =
        secured {
            assertThrows<Exception> { jsonClient().webSocket(Api.EVENTS) { incoming.receive() } }
        }

    @Test
    fun `pairing errors map to clear statuses`() =
        secured {
            val client = jsonClient()
            client.pair("000000").let {
                it.status shouldBe HttpStatusCode.Conflict
                it.body<ErrorDto>().code shouldBe "no_pairing_in_progress"
            }
            val pin = runBlocking { pairing.startPairing().pin }
            val wrong = if (pin == "000000") "111111" else "000000"
            client.pair(wrong).let {
                it.status shouldBe HttpStatusCode.Unauthorized
                it.body<ErrorDto>().code shouldBe "invalid_pin"
            }
            clock.now += 120_001
            client.pair(pin).body<ErrorDto>().code shouldBe "pin_expired"
            client
                .post(Api.PAIR) {
                    contentType(ContentType.Application.Json)
                    setBody("{}")
                }.status shouldBe HttpStatusCode.BadRequest
        }

    @Test
    fun `eleventh request within one second is 429, next second is fine`() {
        var now = 1_000L
        val limiter = RateLimitGuard(nowMillis = { now })
        secured(HttpSecurity(publicGuards = listOf(limiter))) {
            val client = jsonClient()
            repeat(10) { client.get(Api.STATUS).status shouldBe HttpStatusCode.OK }
            val limited = client.get(Api.STATUS)
            limited.status shouldBe HttpStatusCode.TooManyRequests
            limited.headers[HttpHeaders.RetryAfter] shouldBe "1"
            limited.body<ErrorDto>().code shouldBe "rate_limited"
            now += 1_000
            client.get(Api.STATUS).status shouldBe HttpStatusCode.OK
        }
    }

    @Test
    fun `rate limit is per client`() {
        val limiter = RateLimitGuard(maxPerSecond = 2, nowMillis = { 0L })
        limiter.allow("192.168.1.10") shouldBe true
        limiter.allow("192.168.1.10") shouldBe true
        limiter.allow("192.168.1.10") shouldBe false
        limiter.allow("192.168.1.11") shouldBe true
    }

    @Test
    fun `a limited client is not forgotten while it keeps knocking`() {
        var now = 0L
        val limiter = RateLimitGuard(maxPerSecond = 1, nowMillis = { now }, maxClients = 2)
        limiter.allow("192.168.1.10") shouldBe true
        limiter.allow("192.168.1.11") shouldBe true
        limiter.allow("192.168.1.10") shouldBe false
        // A third client must evict the least recently seen one, not the first inserted.
        limiter.allow("192.168.1.12") shouldBe true
        limiter.allow("192.168.1.10") shouldBe false
    }

    @Test
    fun `idle clients are purged before an active one is evicted`() {
        var now = 0L
        val limiter = RateLimitGuard(maxPerSecond = 1, nowMillis = { now }, maxClients = 2)
        limiter.allow("192.168.1.11") shouldBe true
        now = 500
        limiter.allow("192.168.1.10") shouldBe true
        now = 900
        limiter.allow("192.168.1.11") shouldBe false
        now = 1_100 // .11 has an empty window now, .10 is still limited
        limiter.allow("192.168.1.12") shouldBe true
        limiter.allow("192.168.1.10") shouldBe false
    }

    @Test
    fun `IPv6 clients share one budget per 64-bit prefix`() {
        val limiter = RateLimitGuard(maxPerSecond = 2, nowMillis = { 0L })
        limiter.allow("fd12:3456:789a:1::1") shouldBe true
        limiter.allow("[fd12:3456:789a:1::beef%eth0]") shouldBe true
        limiter.allow("fd12:3456:789a:1:ffff::2") shouldBe false
        limiter.allow("fd12:3456:789a:2::1") shouldBe true
        RateLimitGuard.clientKey("192.168.1.10") shouldBe "192.168.1.10"
        RateLimitGuard.clientKey("::ffff:192.168.1.10") shouldBe "192.168.1.10"
    }

    @Test
    fun `public clients are refused before anything else, pairing included`() =
        secured(HttpSecurity(publicGuards = listOf(PrivateNetworkGuard { "8.8.8.8" }), protectedGuards = listOf(BearerGuard(pairing)))) {
            val client = jsonClient()
            client.get(Api.STATUS).let {
                it.status shouldBe HttpStatusCode.Forbidden
                it.body<ErrorDto>().code shouldBe "forbidden_network"
            }
            client.pair("123456").status shouldBe HttpStatusCode.Forbidden
            // Unknown routes too: a public client must not learn which paths exist.
            client.get("/inconnu").status shouldBe HttpStatusCode.Forbidden
            client.post("/v1/inconnu").status shouldBe HttpStatusCode.Forbidden
        }

    @Test
    fun `oversized or unbounded bodies are refused with 413 before authentication`() =
        secured {
            val client = jsonClient()
            val huge = """{"pin":"123456","deviceName":"${"x".repeat(17 * 1024)}"}"""
            listOf(Api.PAIR, Api.UTTERANCES).forEach { route ->
                val response =
                    client.post(route) {
                        contentType(ContentType.Application.Json)
                        setBody(huge)
                    }
                response.status shouldBe HttpStatusCode.PayloadTooLarge
                response.body<ErrorDto>().code shouldBe "payload_too_large"
            }
            val chunked =
                client.post(Api.PAIR) {
                    setBody(
                        object : OutgoingContent.WriteChannelContent() {
                            override val contentType = ContentType.Application.Json

                            override suspend fun writeTo(channel: ByteWriteChannel) {
                                channel.writeStringUtf8("""{"pin":"123456","deviceName":"x"}""")
                            }
                        },
                    )
                }
            chunked.status shouldBe HttpStatusCode.PayloadTooLarge
            // A small body still goes through to the use case.
            client.pair("000000").status shouldBe HttpStatusCode.Conflict
        }

    @Test
    fun `only the photo route accepts a large body, up to its own bound, and still needs the token`() =
        secured {
            val client = jsonClient()
            val photo = ByteArray(2 * 1024 * 1024)
            val noToken =
                client.post("${Api.DISPLAY_PHOTO}?from=Papa") {
                    contentType(ContentType.Image.JPEG)
                    setBody(photo)
                }
            noToken.status shouldBe HttpStatusCode.Unauthorized
            val tooBig =
                client.post("${Api.DISPLAY_PHOTO}?from=Papa") {
                    contentType(ContentType.Image.JPEG)
                    setBody(ByteArray(4 * 1024 * 1024))
                }
            tooBig.status shouldBe HttpStatusCode.PayloadTooLarge
            val elsewhere =
                client.post(Api.DISPLAY_MESSAGE) {
                    contentType(ContentType.Application.Json)
                    setBody(photo)
                }
            elsewhere.status shouldBe HttpStatusCode.PayloadTooLarge
        }

    @Test
    fun `unknown routes count against the rate limit`() {
        val limiter = RateLimitGuard(maxPerSecond = 2, nowMillis = { 0L })
        secured(HttpSecurity(publicGuards = listOf(limiter))) {
            val client = jsonClient()
            repeat(2) { client.get("/inconnu").status shouldBe HttpStatusCode.NotFound }
            client.get("/inconnu").status shouldBe HttpStatusCode.TooManyRequests
            client.get(Api.STATUS).status shouldBe HttpStatusCode.TooManyRequests
        }
    }

    @Test
    fun `private ranges are recognized`() {
        listOf(
            "192.168.1.43",
            "10.0.0.2",
            "172.16.5.4",
            "172.31.255.255",
            "127.0.0.1",
            "169.254.1.1",
            "::1",
            "fe80::1",
            "fd12:3456::1",
            "[::1]",
            "localhost",
        ).forEach { PrivateNetworkGuard.isPrivate(it) shouldBe true }
        listOf("8.8.8.8", "172.32.0.1", "100.64.0.1", "2a01:cb00::1", "example.com", "", "999.1.1.1")
            .forEach { PrivateNetworkGuard.isPrivate(it) shouldBe false }
    }

    @Test
    fun `the token never appears in logs nor in error bodies`() {
        val captured = ByteArrayOutputStream()
        val (out, err) = System.out to System.err
        System.setOut(PrintStream(captured, true))
        System.setErr(PrintStream(captured, true))
        lateinit var token: String
        val bodies = StringBuilder()
        try {
            secured {
                val client = jsonClient()
                val pin = runBlocking { pairing.startPairing().pin }
                token = client.pair(pin).body<PairResponse>().token
                bodies.append(client.get(Api.STATUS) { bearerAuth(token) }.bodyAsText())
                bodies.append(client.get(Api.STATUS) { bearerAuth(token + "x") }.bodyAsText())
                bodies.append(client.post(Api.UTTERANCES) { bearerAuth(token) }.bodyAsText())
            }
        } finally {
            System.setOut(out)
            System.setErr(err)
        }
        captured.toString() shouldNotContain token
        bodies.toString() shouldNotContain token
    }
}
