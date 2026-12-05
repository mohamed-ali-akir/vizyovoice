package dev.vizyovoice.remote.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Display choices of this phone, kept when the projector is forgotten. */
interface UiPreferences {
    /** "Télécommande Papa": six big buttons and a big microphone, nothing else. */
    val simpleMode: Flow<Boolean>

    suspend fun setSimpleMode(enabled: Boolean)

    /** Not persisted: for tests and previews. */
    class InMemory(
        initial: Boolean = false,
    ) : UiPreferences {
        private val state = MutableStateFlow(initial)
        override val simpleMode: Flow<Boolean> = state

        override suspend fun setSimpleMode(enabled: Boolean) {
            state.value = enabled
        }
    }
}

class DataStoreUiPreferences(
    private val dataStore: DataStore<Preferences>,
) : UiPreferences {
    override val simpleMode: Flow<Boolean> = dataStore.data.map { it[SIMPLE_MODE] ?: false }.distinctUntilChanged()

    override suspend fun setSimpleMode(enabled: Boolean) {
        dataStore.edit { it[SIMPLE_MODE] = enabled }
    }

    private companion object {
        val SIMPLE_MODE = booleanPreferencesKey("simple_mode")
    }
}
