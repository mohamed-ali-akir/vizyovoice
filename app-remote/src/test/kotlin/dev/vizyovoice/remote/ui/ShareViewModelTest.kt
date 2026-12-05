package dev.vizyovoice.remote.ui

import dev.vizyovoice.contracts.FeedbackDto
import dev.vizyovoice.remote.R
import dev.vizyovoice.remote.data.ApiError
import dev.vizyovoice.remote.data.ApiResult
import dev.vizyovoice.remote.data.UiPreferences
import dev.vizyovoice.remote.testing.FakeProjectorApi
import dev.vizyovoice.remote.testing.MainDispatcherExtension
import dev.vizyovoice.remote.ui.share.ShareViewModel
import dev.vizyovoice.remote.ui.share.Shared
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(MainDispatcherExtension::class)
class ShareViewModelTest {
    private val api = FakeProjectorApi()
    private val preferences = UiPreferences.InMemory(sender = "Papa")
    private var unauthorized = 0
    private var prepared: ByteArray? = ByteArray(1_000)

    private fun viewModel(shared: Shared) = ShareViewModel(shared, api, preferences, { prepared }) { unauthorized++ }

    @Test
    fun `a shared text goes to the screen with the remembered first name`() =
        runTest {
            val viewModel = viewModel(Shared.Text("  Le dîner est prêt  "))
            viewModel.state.value.sender shouldBe "Papa"
            viewModel.state.value.text shouldBe "Le dîner est prêt"
            viewModel.send()
            api.sent shouldBe listOf("message Papa: Le dîner est prêt")
            viewModel.state.value.sent shouldBe UiText.Res(R.string.share_sent)
            viewModel.send()
            api.sent.size shouldBe 1
        }

    @Test
    fun `a shared photo is prepared then sent with its optional caption, and the new name is remembered`() =
        runTest {
            val viewModel = viewModel(Shared.Photo("content://media/1"))
            viewModel.state.value.isPhoto shouldBe true
            viewModel.onSenderChange(" Sarah ")
            viewModel.send()
            api.sent shouldBe listOf("photo Sarah: null (1000 B)")
            preferences.senderName.first() shouldBe "Sarah"

            val captioned = viewModel(Shared.Photo("content://media/2"))
            captioned.onTextChange("La plage")
            captioned.send()
            api.sent.last() shouldBe "photo Sarah: La plage (1000 B)"
        }

    @Test
    fun `missing name or text, or an unreadable photo, are said before anything is sent`() =
        runTest {
            val noName = ShareViewModel(Shared.Text("coucou"), api, UiPreferences.InMemory(), { prepared }) {}
            noName.send()
            noName.state.value.error shouldBe UiText.Res(R.string.share_sender_missing)

            val empty = viewModel(Shared.Text(" "))
            empty.send()
            empty.state.value.error shouldBe UiText.Res(R.string.share_text_missing)

            prepared = null
            val unreadable = viewModel(Shared.Photo("content://gone"))
            unreadable.send()
            unreadable.state.value.error shouldBe UiText.Res(R.string.share_photo_unreadable)
            unreadable.state.value.sending shouldBe false
            api.sent.shouldBeEmpty()
        }

    @Test
    fun `a refusal shows the projector's words, an expired pairing goes back to pairing`() =
        runTest {
            api.sendResult = ApiResult.Success(FeedbackDto(false, "La photo est trop lourde."))
            val refused = viewModel(Shared.Photo("content://media/1"))
            refused.send()
            refused.state.value.error shouldBe UiText.Raw("La photo est trop lourde.")
            refused.state.value.sent
                .shouldBeNull()

            api.sendResult = ApiResult.Failure(ApiError.Unauthorized)
            val expired = viewModel(Shared.Text("coucou"))
            expired.send()
            unauthorized shouldBe 1
        }

    @Test
    fun `texts are capped at the projector's bounds`() =
        runTest {
            val viewModel = viewModel(Shared.Text("x".repeat(500)))
            viewModel.state.value.text.length shouldBe 200
            viewModel.onSenderChange("y".repeat(50))
            viewModel.state.value.sender.length shouldBe 30
        }
}
