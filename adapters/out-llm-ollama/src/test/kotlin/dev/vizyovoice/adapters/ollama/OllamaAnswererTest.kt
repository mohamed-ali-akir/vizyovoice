package dev.vizyovoice.adapters.ollama

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class OllamaAnswererTest {
    private var sent = ""

    private fun answerer(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
        wait: Long = 0,
    ) = OllamaAnswerer(
        MockEngine { request ->
            sent = request.body.toByteArray().decodeToString()
            delay(wait)
            respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
        },
        { OllamaConfig("http://pc:11434/", "qwen3.5:9b") },
        timeoutMillis = 3_000,
    )

    @Test
    fun `asks without tools, in French, and reads the answer without markdown`(): Unit =
        runBlocking {
            val body = """{"message":{"role":"assistant","content":"**Le ciel** est bleu.\n- Car l'air diffuse le bleu."}}"""
            answerer(body).answer("pourquoi le ciel est bleu ?") shouldBe "Le ciel est bleu. Car l'air diffuse le bleu."
            sent shouldContain "\"model\":\"qwen3.5:9b\""
            sent shouldContain "pourquoi le ciel est bleu ?"
            sent shouldContain "JE_NE_SAIS_PAS"
            ("\"tools\"" in sent) shouldBe false
        }

    @Test
    fun `the model's unknown marker reaches the domain intact`(): Unit =
        runBlocking {
            answerer("""{"message":{"content":"**JE_NE_SAIS_PAS**"}}""").answer("x") shouldBe "JE_NE_SAIS_PAS"
        }

    @Test
    fun `an error, a broken answer or a slow model give no answer`(): Unit =
        runBlocking {
            answerer("", HttpStatusCode.InternalServerError).answer("x") shouldBe null
            answerer("not json").answer("x") shouldBe null
            answerer("""{"message":{"content":"tard"}}""", wait = 10_000).answer("x") shouldBe null
        }
}
