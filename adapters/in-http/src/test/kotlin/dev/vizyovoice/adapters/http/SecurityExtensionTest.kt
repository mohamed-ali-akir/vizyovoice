package dev.vizyovoice.adapters.http

import dev.vizyovoice.contracts.Api
import dev.vizyovoice.contracts.ErrorDto
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.Test

class SecurityExtensionTest {
    private val deny = RequestGuard { GuardResult.Rejected(HttpStatusCode.Unauthorized, ErrorDto("unauthorized", "Non autorisé.")) }

    @Test
    fun `protected guards block business routes but not public ones`() =
        testApplication {
            val deps = FakeUseCases().dependencies()
            val withPublic =
                HttpDependencies(deps.handleUtterance, deps.executeCommand, deps.manageMacros, deps.getStatus, deps.observeFeedback) {
                    get("/v1/ping") { call.respondText("pong") }
                }
            application { vizyoModule(withPublic, HttpSecurity(protectedGuards = listOf(deny))) }
            val client = jsonClient()
            val blocked = client.get(Api.STATUS)
            blocked.status shouldBe HttpStatusCode.Unauthorized
            blocked.body<ErrorDto>().code shouldBe "unauthorized"
            client.get("/v1/ping").status shouldBe HttpStatusCode.OK
        }

    @Test
    fun `an unexpected error is a 500 that leaks nothing, not a 400`() =
        testApplication {
            val deps = FakeUseCases().dependencies()
            val failing =
                HttpDependencies(deps.handleUtterance, deps.executeCommand, deps.manageMacros, deps.getStatus, deps.observeFeedback) {
                    get("/v1/iae") { throw IllegalArgumentException("internal detail") }
                    get("/v1/ise") { error("internal detail") }
                }
            application { vizyoModule(failing) }
            val client = jsonClient()
            listOf("/v1/iae", "/v1/ise").forEach { path ->
                val response = client.get(path)
                response.status shouldBe HttpStatusCode.InternalServerError
                response.body<ErrorDto>().code shouldBe "internal_error"
                response.bodyAsText() shouldNotContain "internal detail"
            }
        }

    @Test
    fun `public guards apply everywhere`() =
        testApplication {
            application { vizyoModule(FakeUseCases().dependencies(), HttpSecurity(publicGuards = listOf(deny))) }
            jsonClient().get(Api.STATUS).status shouldBe HttpStatusCode.Unauthorized
        }
}
