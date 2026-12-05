package dev.vizyovoice.adapters.android

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import dev.vizyovoice.domain.model.Surah
import dev.vizyovoice.domain.port.outbound.RecitationPort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Recitation verse after verse: the reciter's audio streams from its HTTPS address while the verse is shown full
 * screen, in Arabic and in French. Taking the audio focus pauses the video app; any key of the remote (except the
 * volume) ends the recitation. Main thread only: every state change happens in [Dispatchers.Main].
 */
class AndroidRecitation(
    private val context: Context,
) : RecitationPort {
    private val windows = context.getSystemService(WindowManager::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes =
        AudioAttributes
            .Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    private val focus =
        AudioFocusRequest
            .Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { change -> if (change == AudioManager.AUDIOFOCUS_LOSS) end() }
            .build()

    private var session: Session? = null

    override suspend fun recite(
        surah: Surah,
        fromAyah: Int,
    ): Boolean =
        withContext(Dispatchers.Main) {
            end()
            val start = surah.ayahs.indexOfFirst { it.number >= fromAyah }
            if (start < 0 || !Settings.canDrawOverlays(context)) return@withContext false
            if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return@withContext false
            val view = RecitationView()
            val added = runCatching { windows.addView(view, layoutParams()) }.isSuccess
            if (!added) {
                audio.abandonAudioFocusRequest(focus)
                return@withContext false
            }
            view.requestFocus()
            // Assigned before the first verse: play() checks that it is still the current session.
            val current = Session(surah, view)
            session = current
            current.play(start)
            true
        }

    override suspend fun stop(): Boolean =
        withContext(Dispatchers.Main) {
            val playing = session != null
            end()
            playing
        }

    private fun end() {
        val current = session ?: return
        session = null
        current.release()
        runCatching { windows.removeView(current.view) }
        audio.abandonAudioFocusRequest(focus)
    }

    private fun layoutParams() =
        WindowManager.LayoutParams(
            MATCH,
            MATCH,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_FULLSCREEN or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.OPAQUE,
        )

    /** One recitation: plays verse [index], then the next, until the end of the surah or [release]. */
    private inner class Session(
        private val surah: Surah,
        val view: RecitationView,
    ) {
        private var player: MediaPlayer? = null
        private var failures = 0

        fun play(index: Int) {
            if (session !== this) return
            val ayah = surah.ayahs.getOrNull(index) ?: return end()
            view.show(surah, ayah.number, ayah.arabic, ayah.french)
            player?.release()
            player =
                MediaPlayer().apply {
                    setAudioAttributes(attributes)
                    setOnPreparedListener {
                        failures = 0
                        it.start()
                    }
                    setOnCompletionListener { play(index + 1) }
                    setOnErrorListener { _, _, _ ->
                        failed(index)
                        true
                    }
                    runCatching {
                        setDataSource(ayah.audioUrl)
                        prepareAsync()
                    }.onFailure { failed(index) }
                }
        }

        /** One verse that cannot be fetched is skipped; several in a row (no network) end the recitation. */
        private fun failed(index: Int) {
            failures++
            if (failures >= MAX_FAILURES) end() else view.post { play(index + 1) }
        }

        fun release() {
            player?.release()
            player = null
        }
    }

    /** Surah name on top, the verse in large Arabic, its French meaning under it. */
    private inner class RecitationView : FrameLayout(context) {
        private val title = text(TITLE_SP, ACCENT)
        private val arabic = text(ARABIC_SP, Color.WHITE).apply { textDirection = View.TEXT_DIRECTION_RTL }
        private val french = text(FRENCH_SP, FRENCH_COLOR)

        init {
            isFocusable = true
            isFocusableInTouchMode = true
            setBackgroundColor(BACKGROUND)
            val column =
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(PADDING, PADDING, PADDING, PADDING)
                    listOf(title, arabic, french).forEach { addView(it, LinearLayout.LayoutParams(MATCH, WRAP)) }
                }
            addView(column, LayoutParams(MATCH, MATCH))
        }

        fun show(
            surah: Surah,
            number: Int,
            verse: String,
            meaning: String,
        ) {
            title.text = "${surah.arabicName} · ${surah.name} · $number/${surah.ayahs.size}"
            arabic.text = verse
            french.text = meaning
        }

        private var pressed = false

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode in VOLUME_KEYS) return super.dispatchKeyEvent(event)
            // Only a key pressed while the window is up closes it: the release of the key that was held when it
            // appeared (the end of a long press on the voice button) must not close it at once.
            when (event.action) {
                KeyEvent.ACTION_DOWN -> pressed = true
                KeyEvent.ACTION_UP -> if (pressed) end()
            }
            return true
        }

        private fun text(
            sizeSp: Float,
            color: Int,
        ) = TextView(context).apply {
            gravity = Gravity.CENTER
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            setPadding(0, PADDING / 2, 0, PADDING / 2)
        }
    }

    private companion object {
        const val MAX_FAILURES = 3
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        const val TITLE_SP = 26f
        const val ARABIC_SP = 52f
        const val FRENCH_SP = 28f
        const val PADDING = 64
        const val ACCENT = 0xFFFFC857.toInt()
        const val FRENCH_COLOR = 0xFFD8D4FF.toInt()
        const val BACKGROUND = 0xFF0F1A2E.toInt()
        val VOLUME_KEYS = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE)
    }
}
