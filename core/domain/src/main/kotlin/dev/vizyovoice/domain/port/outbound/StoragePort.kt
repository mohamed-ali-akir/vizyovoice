package dev.vizyovoice.domain.port.outbound

import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.model.PairedDevice
import dev.vizyovoice.domain.model.PrayerAlerts
import dev.vizyovoice.domain.model.Routine

interface StoragePort {
    suspend fun macros(): List<Macro>

    suspend fun saveMacro(macro: Macro)

    /** @return false when no macro had this (normalized) name. */
    suspend fun deleteMacro(name: String): Boolean

    suspend fun routines(): List<Routine>

    /** Adds or replaces the routine with the same (normalized) name. */
    suspend fun saveRoutine(routine: Routine)

    /** @return false when no routine had this (normalized) name. */
    suspend fun deleteRoutine(name: String): Boolean

    suspend fun pairedDevices(): List<PairedDevice>

    suspend fun prayerAlerts(): PrayerAlerts

    suspend fun savePrayerAlerts(alerts: PrayerAlerts)

    suspend fun savePairedDevice(device: PairedDevice)
}
