package dev.vizyovoice.adapters.android

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.os.Build
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import dev.vizyovoice.domain.model.NavKey
import dev.vizyovoice.domain.port.outbound.ClickResult
import dev.vizyovoice.domain.port.outbound.NavigationPort
import dev.vizyovoice.domain.port.outbound.PressResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The voice remote, through [SleepAccessibilityService]: Back and Home are global actions; the arrows and OK use
 * the D-pad global actions from Android 13, and before that (the projector runs Android 11) move the input focus
 * of the app in front node by node, like the remote would.
 */
class AccessibilityNavigation internal constructor(
    private val root: () -> ScreenNode?,
    private val global: (Int) -> Boolean,
    private val hasDpadActions: Boolean,
) : NavigationPort {
    constructor() : this(
        root = { SleepAccessibilityService.current?.rootInActiveWindow?.let(::AndroidNode) },
        global = { action -> SleepAccessibilityService.current?.performGlobalAction(action) ?: false },
        hasDpadActions = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
    )

    override suspend fun press(key: NavKey): PressResult =
        withContext(Dispatchers.Default) {
            when (key) {
                NavKey.BACK -> globalPress(AccessibilityService.GLOBAL_ACTION_BACK)
                NavKey.HOME -> globalPress(AccessibilityService.GLOBAL_ACTION_HOME)
                else -> if (hasDpadActions) globalPress(dpadAction(key)) else moveFocus(key)
            }
        }

    override suspend fun click(text: String): ClickResult =
        withContext(Dispatchers.Default) {
            val window = root() ?: return@withContext ClickResult.UNAVAILABLE
            val node = ScreenSearch.find(window, text) ?: return@withContext ClickResult.NOT_FOUND
            val target = ScreenSearch.clickTarget(node) ?: node
            if (target.click()) ClickResult.CLICKED else ClickResult.REFUSED
        }

    /** False from a global action means the service is gone (it is not connected any more). */
    private fun globalPress(action: Int): PressResult = if (global(action)) PressResult.PRESSED else PressResult.UNAVAILABLE

    private fun moveFocus(key: NavKey): PressResult {
        val window = root() ?: return PressResult.UNAVAILABLE
        // Nothing focused yet (an app just opened): the first press only puts the focus somewhere.
        val focused = window.findFocus()
        val moved =
            when {
                focused == null -> ScreenSearch.firstFocusable(window)?.focus() ?: false

                key == NavKey.OK -> (ScreenSearch.clickTarget(focused) ?: focused).click()

                // Edge of a list, or an app drawn without accessibility nodes: nothing moves, and the user is told.
                else -> focused.focusSearch(direction(key))?.focus() ?: false
            }
        return if (moved) PressResult.PRESSED else PressResult.NOTHING
    }

    private fun direction(key: NavKey): Int =
        when (key) {
            NavKey.UP -> View.FOCUS_UP
            NavKey.DOWN -> View.FOCUS_DOWN
            NavKey.LEFT -> View.FOCUS_LEFT
            else -> View.FOCUS_RIGHT
        }

    // Only called when the device has them (Android 13+): the constants are inlined ints.
    @SuppressLint("InlinedApi")
    private fun dpadAction(key: NavKey): Int =
        when (key) {
            NavKey.UP -> AccessibilityService.GLOBAL_ACTION_DPAD_UP
            NavKey.DOWN -> AccessibilityService.GLOBAL_ACTION_DPAD_DOWN
            NavKey.LEFT -> AccessibilityService.GLOBAL_ACTION_DPAD_LEFT
            NavKey.RIGHT -> AccessibilityService.GLOBAL_ACTION_DPAD_RIGHT
            else -> AccessibilityService.GLOBAL_ACTION_DPAD_CENTER
        }
}

/** What the navigation needs from a node of the window in front: [AndroidNode] on the device, fakes in tests. */
internal interface ScreenNode {
    /** Text and description, as shown or read aloud. */
    val labels: List<String>
    val isVisible: Boolean
    val isClickable: Boolean
    val isFocusable: Boolean
    val parent: ScreenNode?
    val children: List<ScreenNode>

    fun findFocus(): ScreenNode?

    fun focusSearch(direction: Int): ScreenNode?

    fun click(): Boolean

    fun focus(): Boolean
}

internal class AndroidNode(
    private val node: AccessibilityNodeInfo,
) : ScreenNode {
    override val labels: List<String>
        get() = listOfNotNull(node.text?.toString(), node.contentDescription?.toString()).filter { it.isNotBlank() }
    override val isVisible: Boolean get() = node.isVisibleToUser
    override val isClickable: Boolean get() = node.isClickable
    override val isFocusable: Boolean get() = node.isFocusable
    override val parent: ScreenNode? get() = node.parent?.let(::AndroidNode)
    override val children: List<ScreenNode>
        get() = (0 until node.childCount).mapNotNull { index -> node.getChild(index)?.let(::AndroidNode) }

    override fun findFocus(): ScreenNode? = node.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.let(::AndroidNode)

    override fun focusSearch(direction: Int): ScreenNode? = node.focusSearch(direction)?.let(::AndroidNode)

    override fun click(): Boolean = node.performAction(AccessibilityNodeInfo.ACTION_CLICK)

    override fun focus(): Boolean = node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
}

/** Finds what the voice named among the visible nodes, accents and case ignored. */
internal object ScreenSearch {
    /** A TV screen holds a few hundred nodes; the cap keeps a huge web page cheap. */
    private const val MAX_NODES = 1_500

    /** A label is usually a child of the clickable card or button, a few levels up. */
    private const val MAX_CLIMB = 6
    private val MARKS = Regex("\\p{Mn}+")
    private val NOT_LETTERS = Regex("[^a-z0-9]+")

    fun keys(text: String): String =
        java.text.Normalizer
            .normalize(text, java.text.Normalizer.Form.NFD)
            .replace(MARKS, "")
            .lowercase()
            .replace(NOT_LETTERS, " ")
            .trim()

    /** 0 for the whole label, 1 for its first words, 2 for words inside it; null when [label] does not hold [spoken]. */
    fun score(
        spoken: String,
        label: String,
    ): Int? {
        val wanted = keys(spoken)
        val shown = keys(label)
        return when {
            wanted.isEmpty() || shown.isEmpty() -> null
            shown == wanted -> 0
            shown.startsWith("$wanted ") -> 1
            " $shown ".contains(" $wanted ") -> 2
            else -> null
        }
    }

    /** Best visible match, the first in reading order when several are as good. */
    fun find(
        root: ScreenNode,
        spoken: String,
    ): ScreenNode? =
        visible(root)
            .mapNotNull { node ->
                node.labels
                    .mapNotNull { score(spoken, it) }
                    .minOrNull()
                    ?.let { node to it }
            }.minByOrNull { it.second }
            ?.first

    fun clickTarget(node: ScreenNode): ScreenNode? = generateSequence(node) { it.parent }.take(MAX_CLIMB).firstOrNull { it.isClickable }

    fun firstFocusable(root: ScreenNode): ScreenNode? = visible(root).firstOrNull { it.isFocusable }

    /** Breadth-first, so that the reading order follows the screen from top to bottom roughly. */
    private fun visible(root: ScreenNode): List<ScreenNode> {
        val found = mutableListOf<ScreenNode>()
        val queue = ArrayDeque(listOf(root))
        var seen = 0
        while (queue.isNotEmpty() && seen < MAX_NODES) {
            val node = queue.removeFirst()
            seen++
            if (node.isVisible) found += node
            queue.addAll(node.children)
        }
        return found
    }
}
