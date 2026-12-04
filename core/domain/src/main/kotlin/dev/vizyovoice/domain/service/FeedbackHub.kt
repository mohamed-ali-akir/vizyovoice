package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.model.Feedback
import dev.vizyovoice.domain.port.inbound.ObserveFeedback
import dev.vizyovoice.domain.port.outbound.OverlayPort
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Publishes every feedback to the projector overlay and to subscribers (phone WebSocket). */
class FeedbackHub(
    private val overlay: OverlayPort,
) : ObserveFeedback {
    private val flow =
        MutableSharedFlow<Feedback>(extraBufferCapacity = BUFFER, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    override val feedback: SharedFlow<Feedback> = flow.asSharedFlow()

    suspend fun publish(feedback: Feedback): Feedback {
        safely(Unit) { overlay.show(feedback.message) }
        flow.emit(feedback)
        return feedback
    }

    private companion object {
        const val BUFFER = 16
    }
}
