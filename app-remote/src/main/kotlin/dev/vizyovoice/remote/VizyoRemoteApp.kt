package dev.vizyovoice.remote

import android.app.Application
import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import dev.vizyovoice.remote.data.ApiClient
import dev.vizyovoice.remote.data.DataStoreUiPreferences
import dev.vizyovoice.remote.data.NsdDiscovery
import dev.vizyovoice.remote.data.PairingStore
import dev.vizyovoice.remote.data.ProjectorDiscovery
import dev.vizyovoice.remote.data.ProjectorStore
import dev.vizyovoice.remote.data.UiPreferences
import dev.vizyovoice.remote.data.asProvider

private val Context.projectorDataStore: DataStore<Preferences> by preferencesDataStore(name = "projector")

/** Manual dependency injection: the phone app is small, no DI framework. */
class AppContainer(
    context: Context,
) {
    val store: PairingStore = ProjectorStore(context.projectorDataStore)

    val preferences: UiPreferences = DataStoreUiPreferences(context.projectorDataStore)

    val apiClient: ApiClient by lazy { ApiClient(ApiClient.createHttpClient(), store.asProvider()) }

    val discovery: ProjectorDiscovery = NsdDiscovery(context)

    /** Name shown on the projector in the list of paired phones. */
    val deviceName: String = Build.MODEL.orEmpty()
}

class VizyoRemoteApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
