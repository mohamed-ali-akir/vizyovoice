package dev.vizyovoice.adapters.android

import android.accessibilityservice.AccessibilityService
import android.view.View
import dev.vizyovoice.domain.model.NavKey
import dev.vizyovoice.domain.port.outbound.ClickResult
import dev.vizyovoice.domain.port.outbound.PressResult
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class AccessibilityNavigationTest {
    /** A node of a fake window; [log] records clicks and focus moves. */
    private class Node(
        val name: String,
        override val labels: List<String> = emptyList(),
        override val isClickable: Boolean = false,
        override val isFocusable: Boolean = false,
        override val isVisible: Boolean = true,
        val log: MutableList<String>,
        vararg kids: Node,
        private val clickWorks: Boolean = true,
    ) : ScreenNode {
        override var parent: ScreenNode? = null
        override val children: List<ScreenNode> = kids.toList().onEach { it.parent = this }
        var focused: Node? = null
        val next = mutableMapOf<Int, Node>()

        override fun findFocus(): ScreenNode? = focused

        override fun focusSearch(direction: Int): ScreenNode? = next[direction]

        override fun click(): Boolean {
            log += "click $name"
            return clickWorks
        }

        override fun focus(): Boolean {
            log += "focus $name"
            return true
        }
    }

    private val log = mutableListOf<String>()
    private val hidden = Node("hidden", listOf("Profil"), isVisible = false, log = log)
    private val label = Node("label", listOf("Paramètres du profil"), log = log)
    private val card = Node("card", isClickable = true, isFocusable = true, log = log, kids = arrayOf(label))
    private val exact = Node("exact", listOf("profil"), isClickable = true, isFocusable = true, log = log)
    private val disabled = Node("disabled", listOf("Grisé"), isClickable = true, log = log, clickWorks = false)
    private val root = Node("root", log = log, kids = arrayOf(hidden, card, exact, disabled))
    private val globals = mutableListOf<Int>()

    private fun navigation(
        window: ScreenNode? = root,
        dpad: Boolean = false,
    ) = AccessibilityNavigation({ window }, {
        globals += it
        true
    }, dpad)

    @Test
    fun `a click goes to the best visible match, accents and case ignored, or its clickable card`(): Unit =
        runBlocking {
            navigation().click("Profil") shouldBe ClickResult.CLICKED
            navigation().click("parametres") shouldBe ClickResult.CLICKED
            log shouldBe listOf("click exact", "click card")
            log.clear()
            navigation().click("Films") shouldBe ClickResult.NOT_FOUND
            navigation().click("grisé") shouldBe ClickResult.REFUSED
            navigation(window = null).click("Profil") shouldBe ClickResult.UNAVAILABLE
        }

    @Test
    fun `before Android 13 the arrows move the focus and OK clicks the focused card`(): Unit =
        runBlocking {
            // Nothing focused yet: the first press puts the focus on the first focusable node.
            navigation().press(NavKey.DOWN) shouldBe PressResult.PRESSED
            root.focused = card
            card.next[View.FOCUS_RIGHT] = exact
            navigation().press(NavKey.RIGHT) shouldBe PressResult.PRESSED
            // Nothing on the left: said, not pretended.
            navigation().press(NavKey.LEFT) shouldBe PressResult.NOTHING
            root.focused = label
            navigation().press(NavKey.OK) shouldBe PressResult.PRESSED
            log shouldBe listOf("focus card", "focus exact", "click card")
            navigation(window = null).press(NavKey.UP) shouldBe PressResult.UNAVAILABLE
        }

    @Test
    fun `back and home are global actions, and so are the arrows from Android 13`(): Unit =
        runBlocking {
            navigation(window = null).press(NavKey.BACK) shouldBe PressResult.PRESSED
            navigation(window = null).press(NavKey.HOME) shouldBe PressResult.PRESSED
            navigation(dpad = true).press(NavKey.DOWN) shouldBe PressResult.PRESSED
            navigation(dpad = true).press(NavKey.OK) shouldBe PressResult.PRESSED
            globals shouldBe
                listOf(
                    AccessibilityService.GLOBAL_ACTION_BACK,
                    AccessibilityService.GLOBAL_ACTION_HOME,
                    AccessibilityService.GLOBAL_ACTION_DPAD_DOWN,
                    AccessibilityService.GLOBAL_ACTION_DPAD_CENTER,
                )
            log shouldBe emptyList()
        }

    @Test
    fun `a label matches whole words only`() {
        ScreenSearch.score("Profil", "PROFIL") shouldBe 0
        ScreenSearch.score("films", "Films de famille") shouldBe 1
        ScreenSearch.score("famille", "Films de famille") shouldBe 2
        ScreenSearch.score("fil", "Films de famille") shouldBe null
        ScreenSearch.score(" ", "Films") shouldBe null
    }
}
