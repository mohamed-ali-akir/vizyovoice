package dev.vizyovoice.remote.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Display choices of this phone, kept when the projector is forgotten. */
interface UiPreferences {
    /** "Télécommande Papa": six big buttons and a big microphone, nothing else. */
    val simpleMode: Flow<Boolean>

    suspend fun setSimpleMode(enabled: Boolean)

    /** First name shown on the projector with what this phone sends to the screen ("Message de Papa"); "" until set. */
    val senderName: Flow<String>

    suspend fun setSenderName(name: String)

    /** Not persisted: for tests and previews. */
    class InMemory(
        initial: Boolean = false,
        sender: String = "",
    ) : UiPreferences {
        private val state = MutableStateFlow(initial)
        private val name = MutableStateFlow(sender)
        override val simpleMode: Flow<Boolean> = state
        override val senderName: Flow<String> = name

        override suspend fun setSimpleMode(enabled: Boolean) {
            state.value = enabled
        }

        override suspend fun setSenderName(name: String) {
            this.name.value = name.trim()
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

    override val senderName: Flow<String> = dataStore.data.map { it[SENDER_NAME].orEmpty() }.distinctUntilChanged()

    override suspend fun setSenderName(name: String) {
        dataStore.edit { it[SENDER_NAME] = name.trim() }
    }

    private companion object {
        val SIMPLE_MODE = booleanPreferencesKey("simple_mode")
        val SENDER_NAME = stringPreferencesKey("sender_name")
    }
}
