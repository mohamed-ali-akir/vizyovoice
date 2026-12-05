package dev.vizyovoice.remote

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.IntentCompat
import dev.vizyovoice.remote.ui.VizyoRemoteRoot
import dev.vizyovoice.remote.ui.share.Shared
import dev.vizyovoice.remote.ui.theme.VizyoTheme

class MainActivity : ComponentActivity() {
    /** What another app shared with us, until it is sent or dismissed. */
    private val shared = mutableStateOf<Shared?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // A fresh start reads the share from the intent; after a rotation it comes back from the saved state, so a
        // share already sent or dismissed is not offered again.
        shared.value = if (savedInstanceState == null) intent.shared() else savedInstanceState.shared()
        val container = (application as VizyoRemoteApp).container
        setContent {
            VizyoTheme {
                VizyoRemoteRoot(container, shared = shared.value, onShareDone = ::shareDone)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.shared()?.let { shared.value = it }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        when (val current = shared.value) {
            is Shared.Text -> outState.putString(SHARED_TEXT, current.text)
            is Shared.Photo -> outState.putString(SHARED_PHOTO, current.uri)
            null -> Unit
        }
    }

    private fun Bundle.shared(): Shared? = getString(SHARED_TEXT)?.let(Shared::Text) ?: getString(SHARED_PHOTO)?.let(Shared::Photo)

    private fun shareDone() {
        val fromOtherApp = intent?.action == Intent.ACTION_SEND
        shared.value = null
        // Opened by "Partager": go back to the gallery rather than staying on the remote.
        if (fromOtherApp) finish()
    }

    private fun Intent.shared(): Shared? {
        if (action != Intent.ACTION_SEND) return null
        val mime = type.orEmpty()
        return when {
            mime.startsWith("image/") -> {
                IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java)?.let { Shared.Photo(it.toString()) }
            }

            mime == "text/plain" -> {
                getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }?.let(Shared::Text)
            }

            else -> {
                null
            }
        }
    }

    private companion object {
        const val SHARED_TEXT = "shared_text"
        const val SHARED_PHOTO = "shared_photo"
    }
}
