package dev.vizyovoice.remote.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vizyovoice.remote.R
import dev.vizyovoice.remote.data.PairingStore
import dev.vizyovoice.remote.data.ProjectorAddress
import dev.vizyovoice.remote.data.UiPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Screens reachable once paired. */
enum class Destination { Remote, Macros, Routines, Settings }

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
    private val preferences: UiPreferences = UiPreferences.InMemory(),
) : ViewModel() {
    private val destination = MutableStateFlow(Destination.Remote)
    private val notice = MutableStateFlow<UiText?>(null)

    /** "Télécommande Papa" layout on the remote screen; null until the preference is read. */
    val simpleMode: StateFlow<Boolean?> = preferences.simpleMode.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // Stays on Loading until the layout preference is known: a "Papa" user never sees the full remote flash by.
    val screen: StateFlow<Screen> =
        combine(store.pairing, destination, notice, simpleMode.filterNotNull()) { pairing, destination, notice, _ ->
            if (pairing == null) Screen.Pairing(notice) else Screen.Paired(pairing.address, destination)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, Screen.Loading)

    fun setSimpleMode(enabled: Boolean) {
        viewModelScope.launch { preferences.setSimpleMode(enabled) }
    }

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
