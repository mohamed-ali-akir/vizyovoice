package dev.vizyovoice.remote.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Indigo palette of the launcher icon, used when dynamic color (Android 12+) is not available.
private val Indigo900 = Color(0xFF1E1B4B)
private val Indigo600 = Color(0xFF4F46E5)
private val Indigo300 = Color(0xFFA5B4FC)
private val Indigo100 = Color(0xFFE0E7FF)

private val LightColors =
    lightColorScheme(
        primary = Indigo600,
        onPrimary = Color.White,
        primaryContainer = Indigo100,
        onPrimaryContainer = Indigo900,
    )

private val DarkColors =
    darkColorScheme(
        primary = Indigo300,
        onPrimary = Indigo900,
        primaryContainer = Indigo600,
        onPrimaryContainer = Indigo100,
    )

/** Sober Material 3 theme: wallpaper colors when available, indigo otherwise. */
@Composable
fun VizyoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors =
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }

            darkTheme -> {
                DarkColors
            }

            else -> {
                LightColors
            }
        }
    MaterialTheme(colorScheme = colors, content = content)
}
