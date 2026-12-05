package dev.vizyovoice.hub.ui

import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import dev.vizyovoice.adapters.ollama.OllamaInterpreter
import dev.vizyovoice.adapters.storage.SettingsStore
import dev.vizyovoice.domain.port.inbound.GetStatus
import dev.vizyovoice.domain.port.inbound.HomeBoard
import dev.vizyovoice.domain.port.inbound.ObserveFeedback
import dev.vizyovoice.domain.port.inbound.PairDevice
import dev.vizyovoice.hub.service.HubService
import org.koin.android.ext.android.inject

/** Screens of the projector UI, navigated with the D-pad. */
internal enum class Screen { HOME, PAIRING, SETTINGS }

class MainActivity : ComponentActivity() {
    private val status: GetStatus by inject()
    private val feedback: ObserveFeedback by inject()
    private val board: HomeBoard by inject()
    private val pairing: PairDevice by inject()
    private val settings: SettingsStore by inject()
    private val ollama: OllamaInterpreter by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        HubService.start(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var screen by remember { mutableStateOf(Screen.HOME) }
                when (screen) {
                    Screen.HOME -> {
                        HomeScreen(status, feedback, board, Settings.canDrawOverlays(this), onNavigate = { screen = it })
                    }

                    Screen.PAIRING -> {
                        PairingScreen(pairing, onBack = { screen = Screen.HOME })
                    }

                    Screen.SETTINGS -> {
                        SettingsScreen(settings, ollama, onBack = { screen = Screen.HOME })
                    }
                }
            }
        }
    }
}
