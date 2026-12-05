package dev.vizyovoice.adapters.android

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

/**
 * Plays a short spoken WAV (an answer, an announcement) over whatever is on: the video is lowered for the
 * duration (transient focus with ducking) and comes back to its level afterwards.
 */
class AndroidWavPlayer(
    private val context: Context,
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes =
        AudioAttributes
            .Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

    /** Suspends until the sentence has been said (or failed). */
    suspend fun play(wav: ByteArray) {
        val file = withContext(Dispatchers.IO) { File.createTempFile("speech", ".wav", context.cacheDir).apply { writeBytes(wav) } }
        val focus =
            AudioFocusRequest
                .Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes)
                .build()
        try {
            audio.requestAudioFocus(focus)
            withContext(Dispatchers.Main) { playFile(file) }
        } finally {
            audio.abandonAudioFocusRequest(focus)
            withContext(Dispatchers.IO) { file.delete() }
        }
    }

    private suspend fun playFile(file: File) =
        suspendCancellableCoroutine { continuation ->
            val player = MediaPlayer()
            val finish = {
                player.release()
                if (continuation.isActive) continuation.resume(Unit)
            }
            player.setAudioAttributes(attributes)
            player.setOnCompletionListener { finish() }
            player.setOnErrorListener { _, _, _ ->
                finish()
                true
            }
            continuation.invokeOnCancellation { player.release() }
            runCatching {
                player.setDataSource(file.absolutePath)
                player.prepare()
                player.start()
            }.onFailure { finish() }
        }
}
