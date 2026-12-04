package dev.vizyovoice.remote.ui.remote

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vizyovoice.contracts.AppDto
import dev.vizyovoice.contracts.CommandDto
import dev.vizyovoice.contracts.FeedbackDto
import dev.vizyovoice.contracts.MediaActionDto
import dev.vizyovoice.remote.data.ApiError
import dev.vizyovoice.remote.data.ApiResult
import dev.vizyovoice.remote.data.Backoff
import dev.vizyovoice.remote.data.ProjectorApi
import dev.vizyovoice.remote.ui.UiText
import dev.vizyovoice.remote.ui.isRetryable
import dev.vizyovoice.remote.ui.toUiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Quick buttons: direct commands, no AI involved. */
enum class QuickAction(
    val command: CommandDto,
) {
    VolumeDown(CommandDto.AdjustVolume(-QUICK_VOLUME_STEP)),
    VolumeUp(CommandDto.AdjustVolume(QUICK_VOLUME_STEP)),
    Pause(CommandDto.Media(MediaActionDto.PAUSE)),
    Play(CommandDto.Media(MediaActionDto.PLAY)),
    YouTube(CommandDto.LaunchApp(AppDto.YOUTUBE)),
    Netflix(CommandDto.LaunchApp(AppDto.NETFLIX)),
}

const val QUICK_VOLUME_STEP = 10

/** Last answer of the projector, from our own request or pushed by the event stream. */
data class FeedbackUi(
    val message: String,
    val success: Boolean,
    val offline: Boolean,
    val utterance: String?,
)

data class RemoteUiState(
    /** null while unknown (not fetched yet, or projector unreachable). */
    val aiOnline: Boolean? = null,
    val listening: Boolean = false,
    val partialTranscript: String = "",
    val lastUtterance: String? = null,
    val typedText: String = "",
    val sending: Boolean = false,
    val feedback: FeedbackUi? = null,
    val error: UiText? = null,
    val canRetry: Boolean = false,
)

class RemoteViewModel(
    private val api: ProjectorApi,
    private val onUnauthorized: () -> Unit,
) : ViewModel() {
    private val _state = MutableStateFlow(RemoteUiState())
    val state: StateFlow<RemoteUiState> = _state.asStateFlow()

    private var visibleJob: Job? = null
    private var retryAction: (() -> Unit)? = null

    /** Screen visible: poll the status every 30 s and listen to the event stream. */
    fun onVisible() {
        if (visibleJob?.isActive == true) return
        visibleJob =
            viewModelScope.launch {
                launch { pollStatus() }
                launch { listenToEvents() }
            }
    }

    fun onHidden() {
        visibleJob?.cancel()
        visibleJob = null
    }

    fun onListeningChanged(listening: Boolean) {
        _state.update { it.copy(listening = listening, partialTranscript = if (listening) "" else it.partialTranscript) }
    }

    fun onPartialResult(text: String) {
        _state.update { it.copy(partialTranscript = text) }
    }

    fun onFinalResult(text: String) {
        _state.update { it.copy(listening = false, partialTranscript = "") }
        sendUtterance(text)
    }

    fun onSpeechError(
        @StringRes message: Int?,
    ) {
        _state.update {
            it.copy(
                listening = false,
                partialTranscript = "",
                error = message?.let { id -> UiText.Res(id) } ?: it.error,
                canRetry = if (message != null) false else it.canRetry,
            )
        }
    }

    fun onTypedTextChange(text: String) {
        _state.update { it.copy(typedText = text) }
    }

    fun sendTypedText() {
        val text = _state.value.typedText
        if (text.isBlank()) return
        _state.update { it.copy(typedText = "") }
        sendUtterance(text)
    }

    fun sendUtterance(text: String) {
        val sentence = text.trim()
        if (sentence.isEmpty()) return
        _state.update { it.copy(lastUtterance = sentence) }
        execute(retry = { sendUtterance(sentence) }) { api.sendUtterance(sentence) }
    }

    fun sendQuickAction(action: QuickAction) {
        sendCommand(action.command)
    }

    fun sendCommand(command: CommandDto) {
        execute(retry = { sendCommand(command) }) { api.sendCommand(command) }
    }

    fun retry() {
        val action = retryAction ?: return
        retryAction = null
        _state.update { it.copy(error = null, canRetry = false) }
        action()
    }

    fun dismissError() {
        retryAction = null
        _state.update { it.copy(error = null, canRetry = false) }
    }

    private fun execute(
        retry: () -> Unit,
        call: suspend () -> ApiResult<FeedbackDto>,
    ) {
        _state.update { it.copy(sending = true, error = null, canRetry = false) }
        viewModelScope.launch {
            val result = call()
            _state.update { it.copy(sending = false) }
            when (result) {
                is ApiResult.Success -> showFeedback(result.value)
                is ApiResult.Failure -> fail(result.error, retry)
            }
        }
    }

    private suspend fun pollStatus() {
        while (currentCoroutineContext().isActive) {
            fetchStatus()
            delay(STATUS_REFRESH_MS)
        }
    }

    private suspend fun fetchStatus() {
        when (val result = api.status()) {
            is ApiResult.Success -> {
                _state.update {
                    // A successful poll clears a stale "unreachable" message.
                    val clearError = it.error == ApiError.Unreachable.toUiText()
                    it.copy(
                        aiOnline = result.value.aiOnline,
                        error = if (clearError) null else it.error,
                        canRetry = if (clearError) false else it.canRetry,
                    )
                }
            }

            is ApiResult.Failure -> {
                _state.update { it.copy(aiOnline = null) }
                fail(result.error, retry = { viewModelScope.launch { fetchStatus() } })
            }
        }
    }

    private suspend fun listenToEvents() {
        var attempt = 0
        while (currentCoroutineContext().isActive) {
            api
                .events()
                .catch { /* Any transport failure ends this connection: reconnect below. */ }
                .collect { feedback ->
                    attempt = 0
                    showFeedback(feedback)
                }
            delay(Backoff.delayFor(attempt))
            attempt++
        }
    }

    private fun showFeedback(feedback: FeedbackDto) {
        _state.update {
            it.copy(
                feedback =
                    FeedbackUi(
                        message = feedback.message,
                        success = feedback.success,
                        offline = feedback.offline,
                        utterance = feedback.utterance,
                    ),
            )
        }
    }

    private fun fail(
        error: ApiError,
        retry: () -> Unit,
    ) {
        if (error == ApiError.Unauthorized || error == ApiError.NotPaired) {
            onHidden()
            onUnauthorized()
            return
        }
        retryAction = if (error.isRetryable) retry else null
        _state.update { it.copy(error = error.toUiText(), canRetry = error.isRetryable) }
    }

    companion object {
        const val STATUS_REFRESH_MS = 30_000L
    }
}
