package dev.vizyovoice.remote.screens

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import dev.vizyovoice.contracts.CommandDto
import dev.vizyovoice.contracts.RoutineDto
import dev.vizyovoice.remote.data.ApiResult
import dev.vizyovoice.remote.data.UiPreferences
import dev.vizyovoice.remote.testing.FakeProjectorApi
import dev.vizyovoice.remote.ui.routines.RoutinesScreen
import dev.vizyovoice.remote.ui.routines.RoutinesViewModel
import dev.vizyovoice.remote.ui.share.ShareScreen
import dev.vizyovoice.remote.ui.share.ShareViewModel
import dev.vizyovoice.remote.ui.share.Shared
import dev.vizyovoice.remote.ui.theme.VizyoTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders "Envoyer sur l'écran" and the routines list to `build/screenshots/` (Robolectric native graphics). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ShareAndRoutinesScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun shareScreen() {
        val viewModel =
            ShareViewModel(
                Shared.Text("Le dîner est prêt, venez !"),
                FakeProjectorApi(),
                UiPreferences.InMemory(sender = "Papa"),
                { null },
            ) {}
        compose.setContent { VizyoTheme { ShareScreen(viewModel, onDone = {}) } }
        compose.onNodeWithText("Le dîner est prêt, venez !").assertExists()
        compose.onNodeWithText("Papa").assertExists()
        save(compose.onRoot().captureToImage().asAndroidBitmap(), "share.png")
    }

    @Test
    fun routinesScreen() {
        val api =
            FakeProjectorApi().apply {
                routinesResult =
                    ApiResult.Success(
                        listOf(
                            RoutineDto("07:00 Médicaments", 7 * 60, listOf(CommandDto.Announce("Médicaments"))),
                            RoutineDto(
                                "rappel 18 h 30 sortir le linge",
                                18 * 60 + 30,
                                listOf(CommandDto.Announce("Sortir le linge")),
                                once = true,
                            ),
                            RoutineDto(
                                "20:30 mode film",
                                20 * 60 + 30,
                                listOf(CommandDto.RunMacro("mode film")),
                                listOf("FRIDAY", "SATURDAY"),
                            ),
                        ),
                    )
            }
        val viewModel = RoutinesViewModel(api) {}
        compose.setContent { VizyoTheme { RoutinesScreen(viewModel, onBack = {}) } }
        compose.waitForIdle()
        compose.onNodeWithText("07:00 · tous les jours").assertExists()
        compose.onNodeWithText("18:30 · une fois").assertExists()
        save(compose.onRoot().captureToImage().asAndroidBitmap(), "routines.png")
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
