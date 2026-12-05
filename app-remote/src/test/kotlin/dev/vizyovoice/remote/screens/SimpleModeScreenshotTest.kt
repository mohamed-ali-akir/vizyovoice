package dev.vizyovoice.remote.screens

import android.content.Intent
import android.content.pm.ResolveInfo
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.speech.RecognitionService
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import dev.vizyovoice.remote.testing.FakeProjectorApi
import dev.vizyovoice.remote.ui.remote.RemoteScreen
import dev.vizyovoice.remote.ui.remote.RemoteViewModel
import dev.vizyovoice.remote.ui.theme.VizyoTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the simple ("Papa") remote with Robolectric's native graphics and saves it to
 * `build/screenshots/remote-simple.png`: the six big buttons and the large microphone must be on screen.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SimpleModeScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun speechRecognitionAvailable() {
        // Robolectric has no speech service: declare one so that the microphone button is shown.
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val service =
            ResolveInfo().apply {
                serviceInfo =
                    ServiceInfo().apply {
                        packageName = "com.example.speech"
                        name = "com.example.speech.Recognizer"
                    }
            }
        shadowOf(app.packageManager).addResolveInfoForIntent(Intent(RecognitionService.SERVICE_INTERFACE), service)
    }

    @Test
    fun simpleRemote() {
        val viewModel = RemoteViewModel(FakeProjectorApi(), onUnauthorized = {})
        compose.setContent { VizyoTheme { RemoteScreen(viewModel, simple = true, onOpenMacros = {}, onOpenSettings = {}) } }

        listOf("Pause", "Lecture", "Moins fort", "Plus fort", "YouTube", "Prière").forEach {
            compose.onNodeWithText(it).assertExists()
        }
        save(compose.onRoot().captureToImage().asAndroidBitmap(), "remote-simple.png")
    }

    private fun save(
        bitmap: Bitmap,
        name: String,
    ) {
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
    }

    private companion object {
        const val PNG_QUALITY = 100
    }
}
