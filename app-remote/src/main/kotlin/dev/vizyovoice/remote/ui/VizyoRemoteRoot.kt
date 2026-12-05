package dev.vizyovoice.remote.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.vizyovoice.remote.AppContainer
import dev.vizyovoice.remote.ui.macros.MacrosScreen
import dev.vizyovoice.remote.ui.macros.MacrosViewModel
import dev.vizyovoice.remote.ui.pairing.PairingScreen
import dev.vizyovoice.remote.ui.pairing.PairingViewModel
import dev.vizyovoice.remote.ui.remote.RemoteScreen
import dev.vizyovoice.remote.ui.remote.RemoteViewModel
import dev.vizyovoice.remote.ui.routines.RoutinesScreen
import dev.vizyovoice.remote.ui.routines.RoutinesViewModel
import dev.vizyovoice.remote.ui.settings.SettingsScreen
import dev.vizyovoice.remote.ui.share.ShareScreen
import dev.vizyovoice.remote.ui.share.ShareViewModel
import dev.vizyovoice.remote.ui.share.Shared

/** Entry point of the UI: picks the screen from the [AppViewModel] state. */
@Composable
fun VizyoRemoteRoot(
    container: AppContainer,
    shared: Shared? = null,
    onShareDone: () -> Unit = {},
) {
    val app: AppViewModel = viewModel { AppViewModel(container.store, container.preferences) }
    val screen by app.screen.collectAsStateWithLifecycle()
    val simple = app.simpleMode.collectAsStateWithLifecycle().value == true

    when (val current = screen) {
        Screen.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }

        is Screen.Pairing -> {
            val pairing: PairingViewModel =
                viewModel {
                    PairingViewModel(container.discovery, container.apiClient, container.store, container.deviceName)
                }
            PairingScreen(viewModel = pairing, notice = current.notice)
        }

        is Screen.Paired -> {
            if (shared != null) {
                val share: ShareViewModel =
                    viewModel(key = shared.toString()) {
                        ShareViewModel(shared, container.apiClient, container.preferences, container.photos, app::onUnauthorized)
                    }
                BackHandler(onBack = onShareDone)
                ShareScreen(viewModel = share, onDone = onShareDone)
            } else {
                PairedContent(current, container, app, simple)
            }
        }
    }
}

@Composable
private fun PairedContent(
    current: Screen.Paired,
    container: AppContainer,
    app: AppViewModel,
    simple: Boolean,
) {
    if (current.destination != Destination.Remote) BackHandler(onBack = app::back)
    when (current.destination) {
        Destination.Remote -> {
            val remote: RemoteViewModel = viewModel { RemoteViewModel(container.apiClient, app::onUnauthorized) }
            RemoteScreen(
                viewModel = remote,
                simple = simple,
                onOpenMacros = { app.open(Destination.Macros) },
                onOpenRoutines = { app.open(Destination.Routines) },
                onOpenSettings = { app.open(Destination.Settings) },
            )
        }

        Destination.Macros -> {
            val macros: MacrosViewModel = viewModel { MacrosViewModel(container.apiClient, app::onUnauthorized) }
            MacrosScreen(viewModel = macros, onBack = app::back)
        }

        Destination.Routines -> {
            val routines: RoutinesViewModel = viewModel { RoutinesViewModel(container.apiClient, app::onUnauthorized) }
            RoutinesScreen(viewModel = routines, onBack = app::back)
        }

        Destination.Settings -> {
            SettingsScreen(
                address = current.address,
                simple = simple,
                onSimpleChange = app::setSimpleMode,
                onForget = app::forgetProjector,
                onBack = app::back,
            )
        }
    }
}
