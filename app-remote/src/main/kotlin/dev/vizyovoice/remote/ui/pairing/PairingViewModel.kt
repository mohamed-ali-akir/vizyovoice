package dev.vizyovoice.remote.ui.pairing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vizyovoice.remote.data.ApiResult
import dev.vizyovoice.remote.data.DiscoveredProjector
import dev.vizyovoice.remote.data.Pairing
import dev.vizyovoice.remote.data.PairingApi
import dev.vizyovoice.remote.data.PairingStore
import dev.vizyovoice.remote.data.ProjectorAddress
import dev.vizyovoice.remote.data.ProjectorDiscovery
import dev.vizyovoice.remote.ui.UiText
import dev.vizyovoice.remote.ui.toUiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PairingStep { ChooseProjector, EnterPin }

data class PairingUiState(
    val step: PairingStep = PairingStep.ChooseProjector,
    val discovered: List<DiscoveredProjector> = emptyList(),
    val searching: Boolean = false,
    val discoveryFailed: Boolean = false,
    val manualAddress: String = "",
    val manualAddressInvalid: Boolean = false,
    val selected: ProjectorAddress? = null,
    val pin: String = "",
    val inProgress: Boolean = false,
    val error: UiText? = null,
) {
    val canPair: Boolean get() = pin.length == PIN_LENGTH && !inProgress
}

const val PIN_LENGTH = 6

class PairingViewModel(
    private val discovery: ProjectorDiscovery,
    private val api: PairingApi,
    private val store: PairingStore,
    private val deviceName: String,
) : ViewModel() {
    private val _state = MutableStateFlow(PairingUiState())
    val state: StateFlow<PairingUiState> = _state.asStateFlow()

    private var discoveryJob: Job? = null

    /** Starts mDNS discovery (called while the pairing screen is visible). */
    fun startDiscovery() {
        if (discoveryJob?.isActive == true) return
        _state.update { it.copy(searching = true, discoveryFailed = false) }
        discoveryJob =
            viewModelScope.launch {
                discovery
                    .discover()
                    .catch { _state.update { it.copy(discoveryFailed = true) } }
                    .onCompletion { _state.update { it.copy(searching = false) } }
                    .collect { projectors -> _state.update { it.copy(discovered = projectors) } }
            }
    }

    fun stopDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = null
    }

    fun select(projector: DiscoveredProjector) {
        choose(projector.address)
    }

    fun onManualAddressChange(text: String) {
        _state.update { it.copy(manualAddress = text, manualAddressInvalid = false) }
    }

    fun confirmManualAddress() {
        val address = ProjectorAddress.parse(_state.value.manualAddress)
        if (address == null) {
            _state.update { it.copy(manualAddressInvalid = true) }
        } else {
            choose(address)
        }
    }

    fun onPinChange(text: String) {
        _state.update { it.copy(pin = text.filter(Char::isDigit).take(PIN_LENGTH), error = null) }
    }

    fun backToProjectors() {
        _state.update { it.copy(step = PairingStep.ChooseProjector, pin = "", error = null) }
    }

    fun pair() {
        val current = _state.value
        val address = current.selected ?: return
        if (!current.canPair) return
        _state.update { it.copy(inProgress = true, error = null) }
        viewModelScope.launch {
            when (val result = api.pair(address, current.pin, deviceName)) {
                is ApiResult.Success -> {
                    store.save(Pairing(address, result.value))
                    stopDiscovery()
                    _state.value = PairingUiState()
                }

                is ApiResult.Failure -> {
                    _state.update { it.copy(inProgress = false, pin = "", error = result.error.toUiText()) }
                }
            }
        }
    }

    private fun choose(address: ProjectorAddress) {
        _state.update {
            it.copy(
                step = PairingStep.EnterPin,
                selected = address,
                pin = "",
                error = null,
                manualAddressInvalid = false,
            )
        }
    }
}
