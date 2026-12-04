package dev.vizyovoice.hub

import dev.vizyovoice.hub.ui.MosqueId
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class MosqueIdTest {
    @Test
    fun `keeps an identifier and extracts it from a page address`() {
        MosqueId.clean(" m-essalam-cs ") shouldBe "m-essalam-cs"
        MosqueId.clean("https://mawaqit.net/fr/m-essalam-cs") shouldBe "m-essalam-cs"
        MosqueId.clean("https://mawaqit.net/fr/m/M-Essalam-CS/?view=1") shouldBe "m-essalam-cs"
        MosqueId.clean("../../etc passwd") shouldBe "etcpasswd"
    }
}
