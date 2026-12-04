package dev.vizyovoice.remote.ui.remote

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/** Callbacks of [SpeechController], all on the main thread. */
interface SpeechCallbacks {
    fun onListeningChanged(listening: Boolean)

    fun onPartial(text: String)

    fun onFinal(text: String)

    fun onError(code: Int)
}

/**
 * Thin wrapper around [SpeechRecognizer] in French (fr-FR) with partial results.
 * Must be created, used and destroyed on the main thread.
 */
class SpeechController(
    context: Context,
    private val callbacks: SpeechCallbacks,
) {
    private val recognizer: SpeechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)

    private val intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, LANGUAGE)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }

    init {
        recognizer.setRecognitionListener(Listener())
    }

    fun start() {
        callbacks.onListeningChanged(true)
        recognizer.startListening(intent)
    }

    fun stop() {
        recognizer.stopListening()
    }

    fun destroy() {
        recognizer.destroy()
    }

    private inner class Listener : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) = Unit

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() = Unit

        override fun onError(error: Int) {
            callbacks.onListeningChanged(false)
            callbacks.onError(error)
        }

        override fun onResults(results: Bundle?) {
            callbacks.onListeningChanged(false)
            val text = firstResult(results)
            if (text.isNullOrBlank()) callbacks.onError(SpeechRecognizer.ERROR_NO_MATCH) else callbacks.onFinal(text)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            firstResult(partialResults)?.takeIf { it.isNotBlank() }?.let(callbacks::onPartial)
        }

        override fun onEvent(
            eventType: Int,
            params: Bundle?,
        ) = Unit

        private fun firstResult(bundle: Bundle?): String? = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
    }

    private companion object {
        const val LANGUAGE = "fr-FR"
    }
}
