package dev.vizyovoice.adapters.storage

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** Hub settings editable on the projector settings screen. Not a domain concept: adapters configuration. */
@Serializable
data class HubSettings(
    val ollamaUrl: String = DEFAULT_OLLAMA_URL,
    val model: String = DEFAULT_MODEL,
) {
    companion object {
        const val DEFAULT_OLLAMA_URL = "http://192.168.1.43:11434"
        const val DEFAULT_MODEL = "qwen2.5:3b"
    }
}

interface SettingsStore {
    val settings: Flow<HubSettings>

    suspend fun saveSettings(settings: HubSettings)
}
