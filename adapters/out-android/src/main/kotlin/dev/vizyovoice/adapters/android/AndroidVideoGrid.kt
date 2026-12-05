package dev.vizyovoice.adapters.android

import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import dev.vizyovoice.domain.model.BrowseAction
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.port.outbound.VideoGridPort
import dev.vizyovoice.domain.port.outbound.VideoPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The numbered video grid, drawn over any app like the other overlays. Voice picks a number ("mets la 5"); the remote
 * moves between tiles, OK plays the focused one, ◀ on the first column and ▶ on the last one change page, Back closes.
 * Remote actions go through [onCommand], so they are validated, run and spoken exactly like voice commands.
 */
class AndroidVideoGrid internal constructor(
    private val context: Context,
    private val onCommand: (Command) -> Unit,
    private val thumbnails: Thumbnails,
) : VideoGridPort {
    constructor(context: Context, onCommand: (Command) -> Unit) : this(context, onCommand, Thumbnails())

    private val windows = context.getSystemService(WindowManager::class.java)
    private val views = GridViews(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var shown: GridRoot? = null
    private var tiles: List<Tile> = emptyList()
    private var focused = 0
    private var images: Job? = null

    override suspend fun show(page: VideoPage): Boolean =
        withContext(Dispatchers.Main) {
            if (!Settings.canDrawOverlays(context)) return@withContext false
            val root = shown ?: GridRoot(context).takeIf(::attach) ?: return@withContext false
            images?.cancel()
            tiles = page.videos.mapIndexed { index, (number, video) -> views.tile(number, index, video) }
            tiles.forEach { tile -> tile.view.setOnFocusChangeListener(focusListener(tile)) }
            root.removeAllViews()
            root.addView(views.page(page, tiles), FrameLayout.LayoutParams(MATCH, MATCH))
            focused = 0
            tiles.firstOrNull()?.view?.requestFocus()
            images = scope.launch { tiles.forEach { tile -> launch { thumbnails.load(tile.videoId)?.let(tile.image::setImageBitmap) } } }
            true
        }

    override suspend fun close() = withContext(Dispatchers.Main) { remove() }

    override suspend fun isShowing(): Boolean = withContext(Dispatchers.Main) { shown != null }

    /** Keeps the tile's own highlight and remembers which tile the remote is on. */
    private fun focusListener(tile: Tile) =
        tile.view.onFocusChangeListener.let { highlight ->
            View.OnFocusChangeListener { view, hasFocus ->
                highlight?.onFocusChange(view, hasFocus)
                if (hasFocus) focused = tile.index
            }
        }

    private fun attach(root: GridRoot): Boolean {
        val params =
            WindowManager.LayoutParams(
                MATCH,
                MATCH,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_FULLSCREEN or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.OPAQUE,
            )
        val added = runCatching { windows.addView(root, params) }.isSuccess
        if (added) shown = root
        return added
    }

    private fun remove() {
        images?.cancel()
        shown?.let { view -> runCatching { windows.removeView(view) } }
        shown = null
        tiles = emptyList()
    }

    /** What a key does on the grid; null leaves it to Android (moving between tiles, volume). */
    private fun commandFor(keyCode: Int): Command? {
        val tile = tiles.getOrNull(focused) ?: return null
        val column = tile.index % GridViews.COLUMNS
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                Command.PickVideo(tile.number)
            }

            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                Command.BrowseVideos(BrowseAction.NEXT_PAGE).takeIf { column == GridViews.COLUMNS - 1 || tile.index == tiles.lastIndex }
            }

            KeyEvent.KEYCODE_DPAD_LEFT -> {
                Command.BrowseVideos(BrowseAction.PREVIOUS_PAGE).takeIf { column == 0 }
            }

            else -> {
                null
            }
        }
    }

    /** Root of the window: Back closes, OK plays, the page keys browse; the rest moves the focus as usual. */
    private inner class GridRoot(
        context: Context,
    ) : FrameLayout(context) {
        /** Only a key pressed while the grid is up acts: not the release of the voice button held when it appeared. */
        private var pressed: Int? = null

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            val code = event.keyCode
            val command = if (code == KeyEvent.KEYCODE_BACK) null else commandFor(code)
            if (code != KeyEvent.KEYCODE_BACK && command == null) return super.dispatchKeyEvent(event)
            when (event.action) {
                KeyEvent.ACTION_DOWN -> {
                    pressed = code
                }

                KeyEvent.ACTION_UP -> {
                    if (pressed == code) {
                        pressed = null
                        if (command == null) remove() else onCommand(command)
                    }
                }
            }
            return true
        }
    }

    private companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    }
}
