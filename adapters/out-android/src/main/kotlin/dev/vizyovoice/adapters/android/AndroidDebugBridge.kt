package dev.vizyovoice.adapters.android

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import dev.vizyovoice.domain.port.outbound.DebugBridgePort

/**
 * Network ADB through `Settings.Global.ADB_ENABLED`. Closing it needs WRITE_SECURE_SETTINGS, granted once with
 * `adb shell pm grant dev.vizyovoice.hub android.permission.WRITE_SECURE_SETTINGS`.
 */
class AndroidDebugBridge(
    private val context: Context,
) : DebugBridgePort {
    override suspend fun isOpen(): Boolean = Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1

    override suspend fun canClose(): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    override suspend fun close(): Boolean = write(0)

    override suspend fun open(): Boolean = write(1)

    private suspend fun write(value: Int): Boolean =
        canClose() &&
            runCatching { Settings.Global.putInt(context.contentResolver, Settings.Global.ADB_ENABLED, value) }.getOrDefault(false)
}
