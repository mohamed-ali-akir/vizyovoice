package dev.vizyovoice.adapters.android

import android.content.Context
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import dev.vizyovoice.domain.model.Ayah
import dev.vizyovoice.domain.model.Surah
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
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowWindowManagerImpl
import org.robolectric.shadows.util.DataSource

/** The recitation overlay shows the first verse at once and ends on a key pressed while it is up. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AndroidRecitationTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val surah =
        Surah(112, "الإخلاص", "Al-Ikhlaas", (1..4).map { Ayah(it, "آية $it", "verset $it", "https://cdn.example/$it.mp3") })

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        ShadowSettings.setCanDrawOverlays(true)
        surah.ayahs.forEach {
            ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(it.audioUrl), ShadowMediaPlayer.MediaInfo(1_000, 0))
        }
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

    @Test
    fun `the asked verse is on screen as soon as the recitation starts, a key pressed then ends it`(): Unit =
        runBlocking {
            val recitation = AndroidRecitation(context)
            recitation.recite(surah, 2) shouldBe true
            val view = overlays().single()
            view.texts() shouldBe listOf("الإخلاص · Al-Ikhlaas · 2/4", "آية 2", "verset 2")

            // The release of a key held before the overlay appeared does not close it.
            view.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER))
            overlays().size shouldBe 1
            view.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER))
            view.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER))
            overlays().size shouldBe 0
            recitation.stop() shouldBe false
        }

    @Test
    fun `stop by voice closes it, a verse past the end does not start`(): Unit =
        runBlocking {
            val recitation = AndroidRecitation(context)
            recitation.recite(surah, 9) shouldBe false
            overlays().size shouldBe 0
            recitation.recite(surah, 1) shouldBe true
            recitation.stop() shouldBe true
            overlays().size shouldBe 0
        }
}
