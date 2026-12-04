package dev.vizyovoice.hub

import dev.vizyovoice.hub.ui.OllamaUrl
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class OllamaUrlTest {
    @Test
    fun `adds the scheme when missing`() {
        OllamaUrl.normalize(" 192.168.1.43:11434 ") shouldBe "http://192.168.1.43:11434"
    }

    @Test
    fun `keeps a full url and drops the trailing slash`() {
        OllamaUrl.normalize("http://pc.local:11434/") shouldBe "http://pc.local:11434"
        OllamaUrl.normalize("https://ollama.lan") shouldBe "https://ollama.lan"
    }

    @Test
    fun `rejects what Ktor could not parse`() {
        OllamaUrl.normalize("") shouldBe null
        OllamaUrl.normalize("ftp://pc:11434") shouldBe null
        OllamaUrl.normalize("http://pc:11434/api/chat") shouldBe null
        OllamaUrl.normalize("192.168.1.43 11434") shouldBe null
    }
}
