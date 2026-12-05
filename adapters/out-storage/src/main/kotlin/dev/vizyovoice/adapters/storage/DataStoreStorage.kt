package dev.vizyovoice.adapters.storage

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.vizyovoice.domain.model.AlertMode
import dev.vizyovoice.domain.model.KidMode
import dev.vizyovoice.domain.model.KidUsage
import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.model.PairedDevice
import dev.vizyovoice.domain.model.Prayer
import dev.vizyovoice.domain.model.PrayerAlerts
import dev.vizyovoice.domain.model.Routine
import dev.vizyovoice.domain.port.outbound.KidModeStorePort
import dev.vizyovoice.domain.port.outbound.StoragePort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

/** DataStore-backed storage: macros, routines, paired devices and hub settings, each as one JSON value. */
class DataStoreStorage internal constructor(
    private val store: DataStore<Preferences>,
) : StoragePort,
    KidModeStorePort,
    SettingsStore {
    override suspend fun macros(): List<Macro> = read(MACROS, macroList).mapNotNull { it.toDomain() }

    override suspend fun saveMacro(macro: Macro) {
        update(MACROS, macroList) { list -> list.filterNot { it.name == macro.name } + macro.toStored() }
    }

    override suspend fun deleteMacro(name: String): Boolean {
        var removed = false
        update(MACROS, macroList) { list ->
            list.filterNot { it.name == name }.also { removed = it.size != list.size }
        }
        return removed
    }

    override suspend fun routines(): List<Routine> = read(ROUTINES, routineList).mapNotNull { it.toDomain() }

    override suspend fun saveRoutine(routine: Routine) {
        update(ROUTINES, routineList) { list -> list.filterNot { it.name == routine.name } + routine.toStored() }
    }

    override suspend fun deleteRoutine(name: String): Boolean {
        var removed = false
        update(ROUTINES, routineList) { list ->
            list.filterNot { it.name == name }.also { removed = it.size != list.size }
        }
        return removed
    }

    override suspend fun pairedDevices(): List<PairedDevice> = read(DEVICES, deviceList).map { it.toDomain() }

    override suspend fun savePairedDevice(device: PairedDevice) {
        update(DEVICES, deviceList) { it + device.toStored() }
    }

    /** Stored as prayer name -> mode; an unknown name or mode (older or newer app) is skipped, its default applies. */
    override suspend fun prayerAlerts(): PrayerAlerts {
        val stored =
            store.data
                .first()[ALERTS]
                ?.let { decode(alertMap, it) }
                .orEmpty()
        return PrayerAlerts(
            stored
                .mapNotNull { (prayer, mode) ->
                    val key = Prayer.entries.firstOrNull { it.name == prayer }
                    val value = AlertMode.entries.firstOrNull { it.name == mode }
                    if (key == null || value == null) null else key to value
                }.toMap(),
        )
    }

    override suspend fun savePrayerAlerts(alerts: PrayerAlerts) {
        store.edit { it[ALERTS] = json.encodeToString(alertMap, alerts.modes.entries.associate { (k, v) -> k.name to v.name }) }
    }

    override suspend fun kidMode(): KidMode =
        store.data
            .first()[KID_MODE]
            ?.let { decode(StoredKidMode.serializer(), it) }
            ?.toDomain() ?: KidMode()

    override suspend fun saveKidMode(mode: KidMode) {
        store.edit { it[KID_MODE] = json.encodeToString(StoredKidMode.serializer(), mode.toStored()) }
    }

    /** A day this version cannot read counts as no minute used. */
    override suspend fun kidUsage(): KidUsage? =
        store.data.first()[KID_USAGE]?.let { decode(StoredKidUsage.serializer(), it) }?.let { stored ->
            runCatching { KidUsage(LocalDate.parse(stored.date), stored.minutes) }.getOrNull()
        }

    override suspend fun saveKidUsage(usage: KidUsage) {
        store.edit {
            it[KID_USAGE] =
                json.encodeToString(
                    StoredKidUsage.serializer(),
                    StoredKidUsage(usage.date.toString(), usage.minutes),
                )
        }
    }

    override val settings: Flow<HubSettings> =
        store.data
            .map { prefs -> prefs[SETTINGS]?.let { decode(HubSettings.serializer(), it) } ?: HubSettings() }
            // The settings screen and the AI wiring must keep working on an unreadable disk: defaults then.
            .catch { emit(HubSettings()) }

    override suspend fun saveSettings(settings: HubSettings) {
        store.edit { it[SETTINGS] = json.encodeToString(HubSettings.serializer(), settings) }
    }

    private suspend fun <T> read(
        key: Preferences.Key<String>,
        serializer: KSerializer<List<T>>,
    ): List<T> = store.data.first()[key]?.let { decode(serializer, it) } ?: emptyList()

    private suspend fun <T> update(
        key: Preferences.Key<String>,
        serializer: KSerializer<List<T>>,
        transform: (List<T>) -> List<T>,
    ) {
        store.edit { prefs ->
            val raw = prefs[key]
            // Rewriting a list we cannot decode would erase every macro or paired phone in it: refuse instead.
            // The use case turns the exception into StorageUnavailable.
            val current = if (raw == null) emptyList() else checkNotNull(decode(serializer, raw)) { "unreadable stored list: $key" }
            prefs[key] = json.encodeToString(serializer, transform(current))
        }
    }

    /** A corrupted value must not brick the hub: it reads as absent. */
    private fun <T> decode(
        serializer: KSerializer<T>,
        raw: String,
    ): T? = runCatching { json.decodeFromString(serializer, raw) }.getOrNull()

    companion object {
        private val MACROS = stringPreferencesKey("macros")
        private val DEVICES = stringPreferencesKey("paired_devices")
        private val ROUTINES = stringPreferencesKey("routines")
        private val ALERTS = stringPreferencesKey("prayer_alerts")
        private val alertMap = MapSerializer(String.serializer(), String.serializer())
        private val SETTINGS = stringPreferencesKey("settings")
        private val KID_MODE = stringPreferencesKey("kid_mode")
        private val KID_USAGE = stringPreferencesKey("kid_usage")
        private val macroList = ListSerializer(StoredMacro.serializer())
        private val deviceList = ListSerializer(StoredDevice.serializer())
        private val routineList = ListSerializer(StoredRoutine.serializer())
        private val json =
            Json {
                ignoreUnknownKeys = true
                classDiscriminator = "type"
            }

        /** One instance per file per process (DataStore rule). [file] must end with `.preferences_pb`. */
        fun create(
            file: File,
            scope: CoroutineScope,
        ): DataStoreStorage =
            DataStoreStorage(
                PreferenceDataStoreFactory.create(
                    // A corrupted file (power cut while writing) starts over empty rather than failing every read.
                    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                    scope = scope,
                ) { file },
            )
    }
}
