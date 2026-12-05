package dev.vizyovoice.adapters.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import dev.vizyovoice.domain.port.outbound.ScreenPort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.math.max

/**
 * What a phone sends to the big screen, drawn full screen over any app (same SYSTEM_ALERT_WINDOW permission as the
 * bubble, so no activity has to be started from the background). Any key of the remote closes it, and it closes by
 * itself after [DISPLAY_MILLIS]. A new send replaces the one on screen.
 */
class AndroidScreen(
    private val context: Context,
) : ScreenPort {
    private val windows = context.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var shown: View? = null
    private val close = Runnable { remove() }

    override suspend fun showMessage(
        from: String,
        text: String,
    ): Boolean =
        present {
            column(
                label("Message de $from", HEADER_SP, ACCENT),
                label(text, MESSAGE_SP, Color.WHITE),
            )
        }

    override suspend fun showPrayer(
        title: String,
        detail: String,
    ): Boolean =
        present {
            column(
                label(title, PRAYER_SP, ACCENT),
                label(detail, HEADER_SP, Color.WHITE),
            )
        }

    override suspend fun showPhoto(
        from: String,
        caption: String?,
        image: ByteArray,
    ): Boolean {
        if (!Settings.canDrawOverlays(context)) return false
        val bitmap = withContext(Dispatchers.Default) { decode(image) } ?: return false
        return present {
            FrameLayout(context).apply {
                addView(
                    ImageView(context).apply {
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setImageBitmap(bitmap)
                    },
                    FrameLayout.LayoutParams(MATCH, MATCH),
                )
                val title = if (caption == null) "Photo de $from" else "Photo de $from : $caption"
                addView(
                    label(title, CAPTION_SP, Color.WHITE).apply { setBackgroundColor(CAPTION_BACKGROUND) },
                    FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM),
                )
            }
        }
    }

    /** Decoded at most at the screen size (a 12 MP photo would not fit in the projector's memory), EXIF rotation applied. */
    private fun decode(image: ByteArray): Bitmap? {
        val metrics = context.resources.displayMetrics
        val maxSide = max(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(MIN_SIDE)
        return runCatching {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(image))) { decoder, info, _ ->
                val largest = max(info.size.width, info.size.height)
                if (largest > maxSide) {
                    val ratio = maxSide.toFloat() / largest
                    decoder.setTargetSize((info.size.width * ratio).toInt(), (info.size.height * ratio).toInt())
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }.getOrNull()
    }

    override suspend fun dismiss() = withContext(Dispatchers.Main) { remove() }

    private suspend fun present(content: () -> View): Boolean =
        withContext(Dispatchers.Main) {
            if (!Settings.canDrawOverlays(context)) return@withContext false
            remove()
            val root = Closable(context).apply { addView(content(), FrameLayout.LayoutParams(MATCH, MATCH)) }
            val params =
                WindowManager.LayoutParams(
                    MATCH,
                    MATCH,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    // Focusable so the remote's keys reach it and close it.
                    WindowManager.LayoutParams.FLAG_FULLSCREEN or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                    PixelFormat.OPAQUE,
                )
            val added = runCatching { windows.addView(root, params) }.isSuccess
            if (added) {
                shown = root
                root.requestFocus()
                handler.postDelayed(close, DISPLAY_MILLIS)
            }
            added
        }

    private fun remove() {
        handler.removeCallbacks(close)
        shown?.let { view -> runCatching { windows.removeView(view) } }
        shown = null
    }

    private fun column(vararg views: View) =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(BACKGROUND)
            setPadding(PADDING, PADDING, PADDING, PADDING)
            views.forEach { addView(it, LinearLayout.LayoutParams(MATCH, WRAP)) }
        }

    private fun label(
        text: String,
        sizeSp: Float,
        color: Int,
    ) = TextView(context).apply {
        this.text = text
        gravity = Gravity.CENTER
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setPadding(PADDING / 2, PADDING / 2, PADDING / 2, PADDING / 2)
    }

    /** Root of the window: takes the focus and closes on any key (OK, Back, Home…). */
    private inner class Closable(
        context: Context,
    ) : FrameLayout(context) {
        init {
            isFocusable = true
            isFocusableInTouchMode = true
            setBackgroundColor(Color.BLACK)
        }

        private var pressed = false

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            // The volume stays the system's: the family may want the video louder while the photo is on.
            if (event.keyCode in VOLUME_KEYS) return super.dispatchKeyEvent(event)
            // Only a key pressed while the window is up closes it: the release of the key that was held when it
            // appeared (the end of a long press on the voice button) must not close it at once.
            when (event.action) {
                KeyEvent.ACTION_DOWN -> pressed = true
                KeyEvent.ACTION_UP -> if (pressed) remove()
            }
            return true
        }
    }

    private companion object {
        const val DISPLAY_MILLIS = 60_000L
        val VOLUME_KEYS = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE)
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        const val MIN_SIDE = 1280
        const val HEADER_SP = 34f
        const val MESSAGE_SP = 56f
        const val PRAYER_SP = 96f
        const val CAPTION_SP = 30f
        const val PADDING = 64
        const val ACCENT = 0xFFFFC857.toInt()
        const val BACKGROUND = 0xFF1E1B4B.toInt()
        const val CAPTION_BACKGROUND = 0xB0000000.toInt()
    }
}
