package dev.vizyovoice.domain.port.outbound

import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.model.PairedDevice

interface StoragePort {
    suspend fun macros(): List<Macro>

    suspend fun saveMacro(macro: Macro)

    /** @return false when no macro had this (normalized) name. */
    suspend fun deleteMacro(name: String): Boolean

    suspend fun pairedDevices(): List<PairedDevice>

    suspend fun savePairedDevice(device: PairedDevice)
}
