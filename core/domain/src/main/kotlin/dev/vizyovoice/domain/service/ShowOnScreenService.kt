package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.Feedback
import dev.vizyovoice.domain.model.Limits
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.port.inbound.ShowOnScreen
import dev.vizyovoice.domain.port.outbound.ScreenPort

/**
 * "Envoyer sur l'écran": the projector shows a phone's message or photo full screen and says who sent it, so
 * the family looks up. The phone sees the outcome as any other feedback.
 */
class ShowOnScreenService(
    private val screen: ScreenPort,
    private val hub: FeedbackHub,
) : ShowOnScreen,
    AssistantActions {
    /**
     * "reprends" (play) closes the full-screen window first, so the video does not restart hidden behind a prayer
     * alert or a photo. Returns null: the play itself still goes to the video.
     */
    override suspend fun run(command: Command): Outcome<String>? {
        if (command is Command.Media && command.action == MediaAction.PLAY) safely(Unit) { screen.dismiss() }
        return null
    }

    override suspend fun message(
        from: String,
        text: String,
    ): Feedback {
        val sender = from.trim()
        val body = text.trim()
        val error =
            senderError(sender)
                ?: DomainError.MessageBlank.takeIf { body.isEmpty() }
                ?: DomainError.MessageTooLong(body.length).takeIf { body.length > Limits.MAX_MESSAGE_LENGTH }
        if (error != null) return failure(error)
        if (!safely(false) { screen.showMessage(sender, body) }) return failure(DomainError.ScreenUnavailable)
        val said = "Message de $sender : $body"
        return hub.publish(Feedback(success = true, message = said), spoken = said, bubble = false)
    }

    override suspend fun photo(
        from: String,
        caption: String?,
        image: ByteArray,
    ): Feedback {
        val sender = from.trim()
        val legend = caption?.trim()?.takeIf { it.isNotEmpty() }
        val error =
            senderError(sender)
                ?: DomainError.MessageTooLong(legend.orEmpty().length).takeIf { legend.orEmpty().length > Limits.MAX_MESSAGE_LENGTH }
                ?: DomainError.PhotoTooLarge(image.size).takeIf { image.size > Limits.MAX_PHOTO_BYTES }
                ?: DomainError.PhotoInvalid.takeUnless { isPhoto(image) }
        if (error != null) return failure(error)
        if (!safely(false) { screen.showPhoto(sender, legend, image) }) return failure(DomainError.ScreenUnavailable)
        val said = if (legend == null) "Photo de $sender" else "Photo de $sender : $legend"
        return hub.publish(Feedback(success = true, message = said), spoken = said, bubble = false)
    }

    private fun senderError(sender: String): DomainError? =
        DomainError.SenderInvalid.takeIf { sender.isEmpty() || sender.length > Limits.MAX_SENDER_LENGTH }

    /** Refusals reach the phone only: nothing is shown nor said on the projector. */
    private fun failure(error: DomainError) = Feedback(success = false, message = error.message, error = error)

    internal companion object {
        private val JPEG = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
        private val PNG = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte())
        private const val RIFF = "RIFF"
        private const val WEBP = "WEBP"
        private const val TAG_LENGTH = 4
        private const val FORMAT_OFFSET = 8

        /** JPEG, PNG or WebP, by their first bytes: the decoder never sees anything else. */
        fun isPhoto(bytes: ByteArray): Boolean =
            bytes.startsWith(JPEG) ||
                bytes.startsWith(PNG) ||
                (
                    bytes.size > FORMAT_OFFSET + TAG_LENGTH &&
                        bytes.ascii(0) == RIFF &&
                        bytes.ascii(FORMAT_OFFSET) == WEBP
                )

        private fun ByteArray.startsWith(prefix: ByteArray) = size > prefix.size && prefix.indices.all { this[it] == prefix[it] }

        private fun ByteArray.ascii(offset: Int) = String(this, offset, TAG_LENGTH, Charsets.US_ASCII)
    }
}
