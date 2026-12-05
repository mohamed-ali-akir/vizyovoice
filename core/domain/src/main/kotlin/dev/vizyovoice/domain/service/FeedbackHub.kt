package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.Feedback
import dev.vizyovoice.domain.port.inbound.ObserveFeedback
import dev.vizyovoice.domain.port.outbound.OverlayPort
import dev.vizyovoice.domain.port.outbound.SpeechPort
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Publishes every feedback to the projector overlay and to subscribers (phone WebSocket). Answers to questions
 * and announcements are also said aloud: a volume change or an app launch is not.
 */
class FeedbackHub(
    private val overlay: OverlayPort,
    private val speech: SpeechPort? = null,
) : ObserveFeedback {
    private val flow =
        MutableSharedFlow<Feedback>(extraBufferCapacity = BUFFER, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    override val feedback: SharedFlow<Feedback> = flow.asSharedFlow()

    /**
     * @param spoken what to say aloud, if anything (by default the message of an answer or an announcement).
     * @param bubble false when the screen already shows the content in full (a photo or a message sent to it).
     */
    suspend fun publish(
        feedback: Feedback,
        spoken: String? = feedback.message.takeIf { feedback.isSpoken() },
        bubble: Boolean = true,
    ): Feedback {
        if (bubble) safely(Unit) { overlay.show(feedback.message) }
        spoken?.let { text -> speech?.let { safely(Unit) { it.say(text) } } }
        flow.emit(feedback)
        return feedback
    }

    private companion object {
        const val BUFFER = 16
    }
}

/** Answers and announcements that succeeded: what someone asked to hear, or what everyone must hear. */
internal fun Feedback.isSpoken(): Boolean = success && executed.any { it is Command.Tell || it is Command.Ask || it is Command.Announce }
