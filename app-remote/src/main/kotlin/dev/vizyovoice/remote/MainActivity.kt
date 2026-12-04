package dev.vizyovoice.remote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.vizyovoice.remote.ui.VizyoRemoteRoot
import dev.vizyovoice.remote.ui.theme.VizyoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as VizyoRemoteApp).container
        setContent {
            VizyoTheme {
                VizyoRemoteRoot(container)
            }
        }
    }
}
