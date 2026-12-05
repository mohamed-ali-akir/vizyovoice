package dev.vizyovoice.domain

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.model.Limits
import dev.vizyovoice.domain.service.FeedbackHub
import dev.vizyovoice.domain.service.ShowOnScreenService
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class ShowOnScreenTest {
    private val screen = FakeScreen()
    private val overlay = FakeOverlay()
    private val speech = FakeSpeech()
    private val service = ShowOnScreenService(screen, FeedbackHub(overlay, speech))

    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 0x10)
    private val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 0x0D, 0x0A)
    private val webp = "RIFF\u0000\u0000\u0000\u0000WEBPVP8 ".toByteArray(Charsets.ISO_8859_1)

    @Test
    fun `a message is shown full screen and said with its sender, without the bubble`(): Unit =
        runBlocking {
            val feedback = service.message("  Papa ", "  Le dîner est prêt  ")
            feedback.success shouldBe true
            feedback.message shouldBe "Message de Papa : Le dîner est prêt"
            screen.shown shouldBe listOf("message Papa: Le dîner est prêt")
            speech.said shouldBe listOf("Message de Papa : Le dîner est prêt")
            overlay.shown.shouldBeEmpty()
        }

    @Test
    fun `a photo is shown with its caption, or announced alone`(): Unit =
        runBlocking {
            service.photo("Sarah", "  ", jpeg).message shouldBe "Photo de Sarah"
            service.photo("Sarah", " La plage ", png).message shouldBe "Photo de Sarah : La plage"
            service.photo("Sarah", null, webp).success shouldBe true
            screen.shown shouldBe listOf("photo Sarah: null (6 B)", "photo Sarah: La plage (6 B)", "photo Sarah: null (16 B)")
            speech.said shouldBe listOf("Photo de Sarah", "Photo de Sarah : La plage", "Photo de Sarah")
        }

    @Test
    fun `invalid sends are refused before the screen, silently on the projector`(): Unit =
        runBlocking {
            service.message(" ", "coucou").error shouldBe DomainError.SenderInvalid
            service.message("x".repeat(Limits.MAX_SENDER_LENGTH + 1), "coucou").error shouldBe DomainError.SenderInvalid
            service.message("Papa", "  ").error shouldBe DomainError.MessageBlank
            service.message("Papa", "x".repeat(201)).error shouldBe DomainError.MessageTooLong(201)
            service.photo("Papa", "x".repeat(201), jpeg).error shouldBe DomainError.MessageTooLong(201)
            service.photo("Papa", null, "<html><script>".toByteArray()).error shouldBe DomainError.PhotoInvalid
            service.photo("Papa", null, "RIFF\u0000\u0000\u0000\u0000AVI LIST".toByteArray()).error shouldBe DomainError.PhotoInvalid
            service.photo("Papa", null, byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())).error shouldBe DomainError.PhotoInvalid
            val huge = jpeg + ByteArray(Limits.MAX_PHOTO_BYTES)
            service.photo("Papa", null, huge).error shouldBe DomainError.PhotoTooLarge(huge.size)
            screen.shown.shouldBeEmpty()
            speech.said.shouldBeEmpty()
            overlay.shown.shouldBeEmpty()
        }

    @Test
    fun `a screen that fails or throws gives a clear error`(): Unit =
        runBlocking {
            screen.works = false
            service.message("Papa", "coucou").error shouldBe DomainError.ScreenUnavailable
            service.photo("Papa", null, jpeg).error shouldBe DomainError.ScreenUnavailable
            speech.said.shouldBeEmpty()
        }

    @Test
    fun `photo too large message is in megabytes`() {
        DomainError.PhotoTooLarge(5 * 1024 * 1024).message shouldBe "La photo est trop lourde (5120 Ko, maximum 3 Mo)."
    }
}
