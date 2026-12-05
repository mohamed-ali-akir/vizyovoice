package dev.vizyovoice.adapters.android

import android.content.Context
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import dev.vizyovoice.domain.model.BrowseAction
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.port.outbound.FoundVideo
import dev.vizyovoice.domain.port.outbound.VideoPage
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowWindowManagerImpl

/** The grid shows numbered tiles; the remote plays, browses and closes through the same commands as the voice. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AndroidVideoGridTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val commands = mutableListOf<Command>()
    private val fetched = mutableListOf<String>()
    private val grid =
        AndroidVideoGrid(
            context,
            { commands += it },
            Thumbnails { url ->
                fetched += url
                null
            },
        )

    private val couscous = FoundVideo("IHahvZ2qvok", "Le secret du couscous", "Cuisiner Ensemble", 294_818, "il y a 9 m.", "19:12")

    private fun page(
        count: Int,
        pageCount: Int = 1,
    ) = VideoPage("Recherche : couscous", (1..count).map { it to couscous.copy(id = "vid%06d".format(it) + "ab") }, 0, pageCount, false)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        ShadowSettings.setCanDrawOverlays(true)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun overlays(): List<View> = Shadow.extract<ShadowWindowManagerImpl>(context.getSystemService(WindowManager::class.java)).views

    private fun View.texts(): List<String> =
        when (this) {
            is TextView -> listOf(text.toString())
            is ViewGroup -> (0 until childCount).flatMap { getChildAt(it).texts() }
            else -> emptyList()
        }

    private fun press(code: Int) {
        val root = overlays().single()
        root.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        root.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    @Test
    fun `tiles show the number, title, channel, views and length, thumbnails come from YouTube`(): Unit =
        runBlocking {
            grid.show(couscous.let { VideoPage("Recherche : couscous", listOf(1 to it), 0, 1, false) }) shouldBe true
            overlays().single().texts() shouldContainAll
                listOf("Recherche : couscous", "1", "19:12", "Le secret du couscous", "Cuisiner Ensemble", "294 k vues · il y a 9 m.")
            fetched shouldBe listOf("https://i.ytimg.com/vi/IHahvZ2qvok/mqdefault.jpg")
            grid.isShowing() shouldBe true
        }

    @Test
    fun `OK plays the focused tile, the arrows at the edges change page, Back closes`(): Unit =
        runBlocking {
            grid.show(page(8, pageCount = 2))
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            commands shouldBe listOf(Command.PickVideo(1), Command.BrowseVideos(BrowseAction.PREVIOUS_PAGE))

            // A new page reuses the same window.
            grid.show(page(1))
            overlays().size shouldBe 1
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            commands.last() shouldBe Command.BrowseVideos(BrowseAction.NEXT_PAGE)

            press(KeyEvent.KEYCODE_BACK)
            overlays().size shouldBe 0
            grid.isShowing() shouldBe false
        }

    @Test
    fun `the release of a key held when the grid appeared does nothing`(): Unit =
        runBlocking {
            grid.show(page(3))
            overlays().single().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER))
            commands shouldBe emptyList()
            ShadowSettings.setCanDrawOverlays(false)
            grid.close()
            grid.show(page(3)) shouldBe false
        }

    @Test
    fun `grid texts in French`() {
        GridText.views(1_234_567) shouldBe "1,2 M vues"
        GridText.views(294_818) shouldBe "294 k vues"
        GridText.views(1_000) shouldBe "1 k vues"
        GridText.views(950) shouldBe "950 vues"
        GridText.views(1) shouldBe "1 vue"
        GridText.views(null) shouldBe ""
        GridText.pageLine(page(8, pageCount = 3).copy(byViews = true)) shouldBe "Page 1 sur 3 · les plus vues d'abord"
        GridText.hint(page(2)) shouldBe "2 vidéos   —   Dites « mets la 1 » · Retour : fermer"
    }
}
