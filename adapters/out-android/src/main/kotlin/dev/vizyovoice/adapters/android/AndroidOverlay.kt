package dev.vizyovoice.adapters.android

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import dev.vizyovoice.domain.port.outbound.OverlayPort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Feedback bubble drawn over any app (SYSTEM_ALERT_WINDOW, granted once with
 * `adb shell appops set <pkg> SYSTEM_ALERT_WINDOW allow`). Falls back to a Toast without the permission.
 * Plain Views on purpose: no Compose runtime in an overlay window, smaller memory footprint.
 */
class AndroidOverlay(
    private val context: Context,
) : OverlayPort {
    private val windows = context.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var bubble: TextView? = null
    private val hide = Runnable { removeBubble() }

    override suspend fun show(text: String) =
        withContext(Dispatchers.Main) {
            if (!Settings.canDrawOverlays(context)) {
                Toast.makeText(context, text, Toast.LENGTH_LONG).show()
                return@withContext
            }
            val view = bubble ?: createBubble().also { bubble = it }
            view.text = text
            handler.removeCallbacks(hide)
            handler.postDelayed(hide, DISPLAY_MILLIS)
        }

    private fun createBubble(): TextView {
        val view =
            TextView(context).apply {
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXT_SP)
                setPadding(PADDING, PADDING / 2, PADDING, PADDING / 2)
                background =
                    GradientDrawable().apply {
                        setColor(BACKGROUND)
                        cornerRadius = RADIUS
                    }
            }
        val params =
            WindowManager
                .LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                    y = MARGIN_BOTTOM
                }
        windows.addView(view, params)
        return view
    }

    private fun removeBubble() {
        bubble?.let { view -> runCatching { windows.removeView(view) }.onFailure { /* already detached */ } }
        bubble = null
    }

    private companion object {
        const val DISPLAY_MILLIS = 4_000L
        const val TEXT_SP = 26f
        const val PADDING = 48
        const val RADIUS = 36f
        const val MARGIN_BOTTOM = 80
        const val BACKGROUND = 0xE01E1B4B.toInt()
    }
}
