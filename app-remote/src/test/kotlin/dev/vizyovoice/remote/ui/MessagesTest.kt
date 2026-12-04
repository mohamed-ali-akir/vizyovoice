package dev.vizyovoice.remote.ui

import android.speech.SpeechRecognizer
import dev.vizyovoice.contracts.AppDto
import dev.vizyovoice.contracts.CommandDto
import dev.vizyovoice.contracts.MediaActionDto
import dev.vizyovoice.remote.R
import dev.vizyovoice.remote.data.ApiError
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class MessagesTest {
    @Test
    fun `server messages are shown as is, generic ones come from resources`() {
        ApiError.InvalidPin("Code incorrect.").toUiText() shouldBe UiText.Raw("Code incorrect.")
        ApiError.InvalidPin(null).toUiText() shouldBe UiText.Res(R.string.error_invalid_pin)
        ApiError.PairingConflict("pairing_locked", "Trop d'essais.").toUiText() shouldBe UiText.Raw("Trop d'essais.")
        ApiError.PairingConflict("pin_expired", " ").toUiText() shouldBe UiText.Res(R.string.error_pairing_conflict)
        ApiError.Forbidden(null).toUiText() shouldBe UiText.Res(R.string.error_forbidden)
        ApiError.Rejected("Nom trop long.").toUiText() shouldBe UiText.Raw("Nom trop long.")
        ApiError.NotFound(null).toUiText() shouldBe UiText.Res(R.string.error_not_found)
    }

    @Test
    fun `transport and protocol errors use their own messages`() {
        ApiError.Unreachable.toUiText() shouldBe UiText.Res(R.string.error_unreachable)
        ApiError.RateLimited.toUiText() shouldBe UiText.Res(R.string.error_rate_limited)
        ApiError.Unauthorized.toUiText() shouldBe UiText.Res(R.string.error_unauthorized)
        ApiError.Unexpected(500).toUiText() shouldBe UiText.Res(R.string.error_unexpected_status, listOf(500))
        ApiError.Unexpected(null).toUiText() shouldBe UiText.Res(R.string.error_unexpected)
    }

    @Test
    fun `only transient errors are retryable`() {
        ApiError.Unreachable.isRetryable shouldBe true
        ApiError.RateLimited.isRetryable shouldBe true
        ApiError.Unexpected(503).isRetryable shouldBe true
        ApiError.Rejected("x").isRetryable shouldBe false
        ApiError.InvalidPin("x").isRetryable shouldBe false
    }

    @Test
    fun `commands are described in French resources`() {
        CommandDto.SetVolume(35).describe() shouldBe UiText.Res(R.string.command_set_volume, listOf(35))
        CommandDto.AdjustVolume(-10).describe() shouldBe UiText.Res(R.string.command_volume_down, listOf(10))
        CommandDto.AdjustVolume(10).describe() shouldBe UiText.Res(R.string.command_volume_up, listOf(10))
        CommandDto.LaunchApp(AppDto.NETFLIX).describe() shouldBe
            UiText.Res(R.string.command_launch_app, listOf(UiText.Res(R.string.app_netflix)))
        CommandDto.Media(MediaActionDto.SEEK_BACK).describe() shouldBe UiText.Res(R.string.media_seek_back)
        CommandDto.SleepTimer(30).describe() shouldBe UiText.Res(R.string.command_sleep_timer, listOf(30))
        CommandDto.ShowMessage("Bonne nuit").describe() shouldBe UiText.Res(R.string.command_show_message, listOf("Bonne nuit"))
    }

    @Test
    fun `speech errors map to helpful messages`() {
        speechErrorMessage(SpeechRecognizer.ERROR_CLIENT).shouldBeNull()
        speechErrorMessage(SpeechRecognizer.ERROR_NO_MATCH) shouldBe R.string.speech_error_no_match
        speechErrorMessage(SpeechRecognizer.ERROR_SPEECH_TIMEOUT) shouldBe R.string.speech_error_timeout
        speechErrorMessage(SpeechRecognizer.ERROR_NETWORK) shouldBe R.string.speech_error_network
        speechErrorMessage(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) shouldBe R.string.speech_error_permission
        speechErrorMessage(12) shouldBe R.string.speech_error_language
        speechErrorMessage(999) shouldBe R.string.speech_error_generic
    }
}
