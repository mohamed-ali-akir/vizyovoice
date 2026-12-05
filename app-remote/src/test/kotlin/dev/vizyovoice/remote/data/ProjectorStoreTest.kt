package dev.vizyovoice.remote.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/**
 * In-memory DataStore: the file-backed one cannot rename its temporary file over an
 * existing one on Windows hosts, which makes it unusable in local unit tests.
 */
private class InMemoryDataStore : DataStore<Preferences> {
    val state = MutableStateFlow(emptyPreferences())
    override val data = state

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        transform(state.value).also { state.value = it }
}

class ProjectorStoreTest {
    private val dataStore = InMemoryDataStore()
    private val store = ProjectorStore(dataStore)
    private val pairing = Pairing(ProjectorAddress("192.168.1.50", 8765), "f".repeat(64))

    @Test
    fun `saves reads and clears the pairing`() =
        runTest {
            store.pairing.first().shouldBeNull()
            store.save(pairing)
            store.pairing.first() shouldBe pairing
            store.asProvider().current() shouldBe pairing
            store.clear()
            store.pairing.first().shouldBeNull()
        }

    @Test
    fun `an incomplete record is not a pairing`() =
        runTest {
            dataStore.state.value = mutablePreferencesOf(stringPreferencesKey("projector_host") to "192.168.1.50")
            store.pairing.first().shouldBeNull()
        }

    @Test
    fun `the simplified remote choice survives forgetting the projector`() =
        runTest {
            val preferences = DataStoreUiPreferences(dataStore)
            preferences.simpleMode.first() shouldBe false
            store.save(pairing)
            preferences.setSimpleMode(true)
            store.clear()
            store.pairing.first().shouldBeNull()
            preferences.simpleMode.first() shouldBe true
        }
}
