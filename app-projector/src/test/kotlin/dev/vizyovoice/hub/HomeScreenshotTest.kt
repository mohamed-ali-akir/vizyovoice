package dev.vizyovoice.hub

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import dev.vizyovoice.domain.model.DailyVerse
import dev.vizyovoice.domain.model.DayForecast
import dev.vizyovoice.domain.model.HomeDay
import dev.vizyovoice.domain.model.Sky
import dev.vizyovoice.domain.model.Weather
import dev.vizyovoice.hub.ui.HomeDashboard
import dev.vizyovoice.hub.ui.HubColors
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the projector's home dashboard (1080p screen) with Robolectric's native graphics and saves it to
 * `build/screenshots/projector-home.png`: clock, both dates, next prayer, weather and the verse must be on screen.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class HomeScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun homeDashboard() {
        val day = HomeDay("Samedi 5 décembre 2026", "25 Joumada al-akhira 1448", "Asr à 14 h 35, dans 35 min")
        val weather = Weather("Chalon", 5, Sky.CLOUDY, DayForecast(2, 8, Sky.RAIN, 40), DayForecast(-1, 6, Sky.CLEAR, 0))
        val verse =
            DailyVerse(
                "Ash-Sharh, 94:5",
                "فَإِنَّ مَعَ ٱلْعُسْرِ يُسْرًا",
                "A côté de la difficulté est, certes, une facilité !",
            )
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                HomeDashboard(
                    "14:00",
                    day,
                    weather,
                    verse,
                    Modifier.fillMaxSize().background(HubColors.Background).padding(horizontal = 56.dp, vertical = 36.dp),
                )
            }
        }

        listOf(
            "14:00",
            "Samedi 5 décembre 2026",
            "25 Joumada al-akhira 1448",
            "Prochaine prière : Asr à 14 h 35, dans 35 min",
            "5°",
            "Aujourd'hui : 2° / 8°, pluie (40 %)",
            "Demain : -1° / 6°, ciel dégagé",
            "Verset du jour",
            "Ash-Sharh, 94:5",
        ).forEach { compose.onNodeWithText(it).assertExists() }
        save(compose.onRoot().captureToImage().asAndroidBitmap(), "projector-home.png")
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
