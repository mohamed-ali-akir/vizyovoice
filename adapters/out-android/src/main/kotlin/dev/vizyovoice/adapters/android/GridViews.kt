package dev.vizyovoice.adapters.android

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import dev.vizyovoice.domain.port.outbound.FoundVideo
import dev.vizyovoice.domain.port.outbound.VideoPage

/** One tile of the grid: its number (what to say), its place on the page, and where its thumbnail goes. */
internal class Tile(
    val number: Int,
    val index: Int,
    val videoId: String,
    val view: View,
    val image: ImageView,
)

/** Builds the grid's views: two rows of four tiles, big numbers, readable from the sofa. */
internal class GridViews(
    private val context: Context,
) {
    private val metrics = context.resources.displayMetrics

    /** Tile width in pixels, so that four tiles and their gaps fill the screen width. */
    private val tileWidth = (metrics.widthPixels - 2 * PADDING - (COLUMNS - 1) * GAP) / COLUMNS

    fun page(
        page: VideoPage,
        tiles: List<Tile>,
    ): View =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BACKGROUND)
            setPadding(PADDING, PADDING / 2, PADDING, PADDING / 2)
            addView(text(page.title, TITLE_SP, ACCENT, bold = true), wrap())
            addView(text(GridText.hint(page), LINE_SP, MUTED, lines = 1), wrap())
            tiles.chunked(COLUMNS).forEach { addView(row(it), LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = GAP }) }
        }

    fun tile(
        number: Int,
        index: Int,
        video: FoundVideo,
    ): Tile {
        val image =
            ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundColor(Color.BLACK)
            }
        val picture =
            FrameLayout(context).apply {
                addView(image, FrameLayout.LayoutParams(MATCH, MATCH))
                addView(badge("$number", NUMBER_SP, ACCENT), FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.START))
                if (video.duration.isNotBlank()) {
                    addView(
                        badge(video.duration, META_SP, Color.WHITE),
                        FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.END),
                    )
                }
            }
        val view =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                isFocusable = true
                isFocusableInTouchMode = true
                setPadding(TILE_PADDING, TILE_PADDING, TILE_PADDING, TILE_PADDING)
                background = frame(focused = false)
                addView(picture, LinearLayout.LayoutParams(MATCH, (tileWidth - 2 * TILE_PADDING) * RATIO_HEIGHT / RATIO_WIDTH))
                addView(text(video.title, VIDEO_SP, Color.WHITE, lines = 2), wrap())
                addView(text(video.channel, META_SP, MUTED, lines = 1), wrap())
                addView(text(GridText.stats(video), META_SP, MUTED, lines = 1), wrap())
                setOnFocusChangeListener { tile, focused ->
                    tile.background = frame(focused)
                    tile
                        .animate()
                        .scaleX(if (focused) ZOOM else 1f)
                        .scaleY(if (focused) ZOOM else 1f)
                        .setDuration(ZOOM_MILLIS)
                        .start()
                }
            }
        return Tile(number, index, video.id, view, image)
    }

    /** A row of tiles; a short last row keeps the same tile width. */
    private fun row(tiles: List<Tile>) =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            for (column in 0 until COLUMNS) {
                val cell = tiles.getOrNull(column)?.view ?: Space(context)
                addView(cell, LinearLayout.LayoutParams(0, WRAP, 1f).apply { if (column > 0) marginStart = GAP })
            }
        }

    private fun frame(focused: Boolean) =
        GradientDrawable().apply {
            cornerRadius = CORNER
            setColor(if (focused) TILE_FOCUSED else TILE)
            setStroke(if (focused) STROKE else 0, ACCENT)
        }

    private fun badge(
        label: String,
        sizeSp: Float,
        color: Int,
    ) = text(label, sizeSp, color, bold = true).apply {
        background =
            GradientDrawable().apply {
                cornerRadius = CORNER
                setColor(BADGE)
            }
        setPadding(BADGE_PADDING * 2, 0, BADGE_PADDING * 2, 0)
    }

    private fun text(
        label: String,
        sizeSp: Float,
        color: Int,
        bold: Boolean = false,
        lines: Int = 0,
    ) = TextView(context).apply {
        text = label
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        if (bold) typeface = Typeface.DEFAULT_BOLD
        if (lines > 0) {
            maxLines = lines
            ellipsize = TextUtils.TruncateAt.END
        }
    }

    private fun wrap() = LinearLayout.LayoutParams(MATCH, WRAP)

    companion object {
        const val COLUMNS = 4
        private const val RATIO_WIDTH = 16
        private const val RATIO_HEIGHT = 8
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        private const val PADDING = 48
        private const val GAP = 24
        private const val TILE_PADDING = 10
        private const val BADGE_PADDING = 4
        private const val STROKE = 6
        private const val CORNER = 12f
        private const val ZOOM = 1.06f
        private const val ZOOM_MILLIS = 120L
        private const val TITLE_SP = 30f
        private const val LINE_SP = 20f
        private const val NUMBER_SP = 30f
        private const val VIDEO_SP = 19f
        private const val META_SP = 15f
        private const val ACCENT = 0xFFFFC857.toInt()
        private const val BACKGROUND = 0xFF0F0D2E.toInt()
        private const val TILE = 0xFF1E1B4B.toInt()
        private const val TILE_FOCUSED = 0xFF35307A.toInt()
        private const val BADGE = 0xC0000000.toInt()
        private const val MUTED = 0xFFB8B5D6.toInt()
    }
}
