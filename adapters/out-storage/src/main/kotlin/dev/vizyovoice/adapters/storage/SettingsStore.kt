package dev.vizyovoice.adapters.storage

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** Hub settings editable on the projector settings screen. Not a domain concept: adapters configuration. */
@Serializable
data class HubSettings(
    val ollamaUrl: String = DEFAULT_OLLAMA_URL,
    val model: String = DEFAULT_MODEL,
    /** Network ADB is closed after this many minutes open (0 = never). */
    val debugAutoOffMinutes: Int = DEFAULT_DEBUG_AUTO_OFF_MINUTES,
    /** Mawaqit identifier of the family's mosque (end of https://mawaqit.net/fr/<id>). */
    val mawaqitSlug: String = DEFAULT_MAWAQIT_SLUG,
    /** Piper speech server on the PC (tools/voice); blank turns spoken answers off. */
    val voiceUrl: String = DEFAULT_VOICE_URL,
) {
    companion object {
        const val DEFAULT_OLLAMA_URL = "http://192.168.1.43:11434"
        const val DEFAULT_MODEL = "qwen3.5:4b"
        const val DEFAULT_DEBUG_AUTO_OFF_MINUTES = 30
        const val DEFAULT_MAWAQIT_SLUG = "m-essalam-cs"
        const val DEFAULT_VOICE_URL = "http://192.168.1.43:5002"
    }
}

interface SettingsStore {
    val settings: Flow<HubSettings>

    suspend fun saveSettings(settings: HubSettings)
}
