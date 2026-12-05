package dev.vizyovoice.remote.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Persistence of the paired projector (address + bearer token). */
interface PairingStore {
    /** The current pairing, or null when the phone is not paired. */
    val pairing: Flow<Pairing?>

    suspend fun save(pairing: Pairing)

    suspend fun clear()
}

/** Gives the API client the credentials of the moment (read at each call). */
fun interface PairingProvider {
    suspend fun current(): Pairing?
}

fun PairingStore.asProvider(): PairingProvider = PairingProvider { pairing.first() }

/**
 * DataStore (Preferences) implementation. The file lives in the app private storage,
 * which is excluded from backups (see data_extraction_rules.xml).
 */
class ProjectorStore(
    private val dataStore: DataStore<Preferences>,
) : PairingStore {
    override val pairing: Flow<Pairing?> =
        dataStore.data
            .map { prefs ->
                val host = prefs[HOST]
                val port = prefs[PORT]
                val token = prefs[TOKEN]
                if (host == null || port == null || token.isNullOrEmpty()) null else Pairing(ProjectorAddress(host, port), token)
            }.distinctUntilChanged()

    override suspend fun save(pairing: Pairing) {
        dataStore.edit { prefs ->
            prefs[HOST] = pairing.address.host
            prefs[PORT] = pairing.address.port
            prefs[TOKEN] = pairing.token
        }
    }

    override suspend fun clear() {
        dataStore.edit { prefs ->
            prefs.remove(HOST)
            prefs.remove(PORT)
            prefs.remove(TOKEN)
        }
    }

    private companion object {
        val HOST = stringPreferencesKey("projector_host")
        val PORT = intPreferencesKey("projector_port")
        val TOKEN = stringPreferencesKey("projector_token")
    }
}
