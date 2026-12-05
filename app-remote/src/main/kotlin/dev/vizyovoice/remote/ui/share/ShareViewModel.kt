package dev.vizyovoice.remote.ui.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vizyovoice.contracts.FeedbackDto
import dev.vizyovoice.remote.R
import dev.vizyovoice.remote.data.ApiError
import dev.vizyovoice.remote.data.ApiResult
import dev.vizyovoice.remote.data.ProjectorApi
import dev.vizyovoice.remote.data.UiPreferences
import dev.vizyovoice.remote.ui.UiText
import dev.vizyovoice.remote.ui.toUiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What another app shared with VizyoRemote ("Partager" → VizyoRemote). */
sealed interface Shared {
    data class Text(
        val text: String,
    ) : Shared

    /** [uri] is a content:// address readable by this app for the duration of the share. */
    data class Photo(
        val uri: String,
    ) : Shared
}

/** Turns a shared photo into a JPEG small enough for the projector; null when it cannot be read. */
fun interface PhotoPreparer {
    suspend fun jpeg(uri: String): ByteArray?
}

data class ShareUiState(
    val sender: String = "",
    /** The message, or the photo's caption. */
    val text: String = "",
    val isPhoto: Boolean = false,
    val sending: Boolean = false,
    val error: UiText? = null,
    /** Set once the projector showed it: the screen says so, then closes. */
    val sent: UiText? = null,
)

class ShareViewModel(
    private val shared: Shared,
    private val api: ProjectorApi,
    private val preferences: UiPreferences,
    private val photos: PhotoPreparer,
    private val onUnauthorized: () -> Unit,
) : ViewModel() {
    private val _state =
        MutableStateFlow(
            ShareUiState(
                text =
                    (shared as? Shared.Text)
                        ?.text
                        ?.trim()
                        ?.take(MAX_TEXT)
                        .orEmpty(),
                isPhoto = shared is Shared.Photo,
            ),
        )
    val state: StateFlow<ShareUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val name = preferences.senderName.first()
            _state.update { if (it.sender.isEmpty()) it.copy(sender = name) else it }
        }
    }

    fun onSenderChange(value: String) = _state.update { it.copy(sender = value.take(MAX_SENDER), error = null) }

    fun onTextChange(value: String) = _state.update { it.copy(text = value.take(MAX_TEXT), error = null) }

    fun send() {
        val current = _state.value
        if (current.sending || current.sent != null) return
        val sender = current.sender.trim()
        val text = current.text.trim()
        val missing =
            when {
                sender.isEmpty() -> R.string.share_sender_missing
                !current.isPhoto && text.isEmpty() -> R.string.share_text_missing
                else -> null
            }
        if (missing != null) {
            _state.update { it.copy(error = UiText.Res(missing)) }
            return
        }
        _state.update { it.copy(sending = true, error = null) }
        viewModelScope.launch {
            preferences.setSenderName(sender)
            val result =
                when (shared) {
                    is Shared.Text -> {
                        api.sendMessage(sender, text)
                    }

                    is Shared.Photo -> {
                        val jpeg = photos.jpeg(shared.uri)
                        if (jpeg == null) {
                            _state.update { it.copy(sending = false, error = UiText.Res(R.string.share_photo_unreadable)) }
                            return@launch
                        }
                        api.sendPhoto(sender, text.ifEmpty { null }, jpeg)
                    }
                }
            finish(result)
        }
    }

    private fun finish(result: ApiResult<FeedbackDto>) {
        when (result) {
            is ApiResult.Success -> {
                val feedback = result.value
                _state.update {
                    if (feedback.success) {
                        it.copy(sending = false, sent = UiText.Res(R.string.share_sent))
                    } else {
                        it.copy(sending = false, error = UiText.Raw(feedback.message))
                    }
                }
            }

            is ApiResult.Failure -> {
                if (result.error == ApiError.Unauthorized || result.error == ApiError.NotPaired) onUnauthorized()
                _state.update { it.copy(sending = false, error = result.error.toUiText()) }
            }
        }
    }

    private companion object {
        /** Same bounds as the projector (domain Limits), so a refusal never comes as a surprise. */
        const val MAX_TEXT = 200
        const val MAX_SENDER = 30
    }
}
