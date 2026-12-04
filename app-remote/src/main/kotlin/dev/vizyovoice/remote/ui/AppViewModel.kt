package dev.vizyovoice.remote.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vizyovoice.remote.R
import dev.vizyovoice.remote.data.PairingStore
import dev.vizyovoice.remote.data.ProjectorAddress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Screens reachable once paired. */
enum class Destination { Remote, Macros, Settings }

/** State-based navigation: the stored pairing decides between the pairing flow and the remote. */
sealed interface Screen {
    data object Loading : Screen

    data class Pairing(
        val notice: UiText?,
    ) : Screen

    /** Only the address is exposed to the UI, never the token. */
    data class Paired(
        val address: ProjectorAddress,
        val destination: Destination,
    ) : Screen
}

class AppViewModel(
    private val store: PairingStore,
) : ViewModel() {
    private val destination = MutableStateFlow(Destination.Remote)
    private val notice = MutableStateFlow<UiText?>(null)

    val screen: StateFlow<Screen> =
        combine(store.pairing, destination, notice) { pairing, destination, notice ->
            if (pairing == null) Screen.Pairing(notice) else Screen.Paired(pairing.address, destination)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, Screen.Loading)

    fun open(target: Destination) {
        destination.value = target
    }

    fun back() {
        destination.value = Destination.Remote
    }

    /** A 401 on an authenticated route: the token is no longer known by the projector. */
    fun onUnauthorized() {
        reset(UiText.Res(R.string.notice_session_expired))
    }

    /** "Forget this projector" from the settings. */
    fun forgetProjector() {
        reset(null)
    }

    private fun reset(message: UiText?) {
        notice.value = message
        destination.value = Destination.Remote
        viewModelScope.launch { store.clear() }
    }
}
