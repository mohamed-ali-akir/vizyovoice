package dev.vizyovoice.remote.ui

import dev.vizyovoice.contracts.AppDto
import dev.vizyovoice.contracts.CommandDto
import dev.vizyovoice.contracts.FeedbackDto
import dev.vizyovoice.contracts.StatusDto
import dev.vizyovoice.remote.R
import dev.vizyovoice.remote.data.ApiError
import dev.vizyovoice.remote.data.ApiResult
import dev.vizyovoice.remote.testing.FakeProjectorApi
import dev.vizyovoice.remote.testing.MainDispatcherExtension
import dev.vizyovoice.remote.ui.remote.FeedbackUi
import dev.vizyovoice.remote.ui.remote.QuickAction
import dev.vizyovoice.remote.ui.remote.RemoteViewModel
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(MainDispatcherExtension::class)
class RemoteViewModelTest {
    private val api = FakeProjectorApi()
    private var unauthorizedCalls = 0
    private val viewModel = RemoteViewModel(api) { unauthorizedCalls++ }

    @Test
    fun `quick actions send direct commands and show the feedback`() =
        runTest {
            api.feedbackResult = ApiResult.Success(FeedbackDto(success = true, message = "Volume 50 %", offline = true))

            viewModel.sendQuickAction(QuickAction.VolumeUp)
            viewModel.sendQuickAction(QuickAction.YouTube)

            api.commands shouldContainExactly listOf(CommandDto.AdjustVolume(10), CommandDto.LaunchApp(AppDto.YOUTUBE))
            viewModel.state.value.feedback shouldBe FeedbackUi("Volume 50 %", success = true, offline = true, utterance = null)
            viewModel.state.value.sending shouldBe false
        }

    @Test
    fun `final speech result is sent as an utterance and kept as last sentence`() =
        runTest {
            viewModel.onListeningChanged(true)
            viewModel.onPartialResult("mets le")
            viewModel.state.value.partialTranscript shouldBe "mets le"

            viewModel.onFinalResult(" mets le son à 30 ")

            api.utterances shouldContainExactly listOf("mets le son à 30")
            viewModel.state.value.lastUtterance shouldBe "mets le son à 30"
            viewModel.state.value.partialTranscript shouldBe ""
            viewModel.state.value.listening shouldBe false
        }

    @Test
    fun `typed text is sent then cleared, blank text is ignored`() =
        runTest {
            viewModel.onTypedTextChange("   ")
            viewModel.sendTypedText()
            api.utterances shouldBe emptyList()

            viewModel.onTypedTextChange("pause")
            viewModel.sendTypedText()
            api.utterances shouldContainExactly listOf("pause")
            viewModel.state.value.typedText shouldBe ""
        }

    @Test
    fun `refused command shows the feedback message as a failure`() =
        runTest {
            api.feedbackResult = ApiResult.Success(FeedbackDto(success = false, message = "Volume hors limites"))
            viewModel.sendCommand(CommandDto.SetVolume(140))
            viewModel.state.value.feedback
                ?.success shouldBe false
            viewModel.state.value.feedback
                ?.message shouldBe "Volume hors limites"
        }

    @Test
    fun `unreachable projector shows a retryable error and retry sends again`() =
        runTest {
            api.feedbackResult = FakeProjectorApi.unreachable
            viewModel.sendQuickAction(QuickAction.Pause)

            viewModel.state.value.error shouldBe UiText.Res(R.string.error_unreachable)
            viewModel.state.value.canRetry shouldBe true

            api.feedbackResult = ApiResult.Success(FeedbackDto(success = true, message = "Pause"))
            viewModel.retry()

            api.commands.size shouldBe 2
            viewModel.state.value.error
                .shouldBeNull()
            viewModel.state.value.feedback
                ?.message shouldBe "Pause"
        }

    @Test
    fun `rate limit shows the too many requests message`() =
        runTest {
            api.feedbackResult = ApiResult.Failure(ApiError.RateLimited)
            viewModel.sendQuickAction(QuickAction.Play)
            viewModel.state.value.error shouldBe UiText.Res(R.string.error_rate_limited)
        }

    @Test
    fun `401 hands over to the pairing screen`() =
        runTest {
            api.feedbackResult = ApiResult.Failure(ApiError.Unauthorized)
            viewModel.sendQuickAction(QuickAction.Play)
            unauthorizedCalls shouldBe 1
            viewModel.state.value.error
                .shouldBeNull()
        }

    @Test
    fun `status is polled every 30 s only while visible`() =
        runTest {
            api.statusResult = ApiResult.Success(StatusDto("0.1.0", 40, emptyList(), aiOnline = false))

            viewModel.onVisible()
            runCurrent()
            api.statusCalls shouldBe 1
            viewModel.state.value.aiOnline shouldBe false

            advanceTimeBy(RemoteViewModel.STATUS_REFRESH_MS + 1)
            api.statusCalls shouldBe 2

            viewModel.onHidden()
            advanceTimeBy(RemoteViewModel.STATUS_REFRESH_MS * 3)
            api.statusCalls shouldBe 2
        }

    @Test
    fun `unreachable status clears the ai state and a later success clears the error`() =
        runTest {
            api.statusResult = FakeProjectorApi.unreachable
            viewModel.onVisible()
            runCurrent()
            viewModel.state.value.aiOnline
                .shouldBeNull()
            viewModel.state.value.error shouldBe UiText.Res(R.string.error_unreachable)

            api.statusResult = ApiResult.Success(StatusDto("0.1.0", 40, emptyList(), aiOnline = true))
            advanceTimeBy(RemoteViewModel.STATUS_REFRESH_MS + 1)
            viewModel.state.value.aiOnline shouldBe true
            viewModel.state.value.error
                .shouldBeNull()
            viewModel.onHidden()
        }

    @Test
    fun `feedback pushed by the event stream updates the feedback zone`() =
        runTest {
            viewModel.onVisible()
            runCurrent()
            api.eventConnections shouldBe 1

            api.events.emit(FeedbackDto(success = true, message = "Netflix lancé", utterance = "lance netflix"))

            viewModel.state.value.feedback shouldBe
                FeedbackUi("Netflix lancé", success = true, offline = false, utterance = "lance netflix")
            viewModel.onHidden()
        }

    @Test
    fun `speech errors show a message, client errors do not`() =
        runTest {
            viewModel.onSpeechError(R.string.speech_error_no_match)
            viewModel.state.value.error shouldBe UiText.Res(R.string.speech_error_no_match)

            viewModel.dismissError()
            viewModel.onSpeechError(null)
            viewModel.state.value.error
                .shouldBeNull()
        }
}
