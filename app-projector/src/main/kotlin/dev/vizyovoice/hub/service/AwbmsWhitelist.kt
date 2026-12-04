package dev.vizyovoice.hub.service

import android.annotation.SuppressLint
import android.os.IBinder
import android.os.Parcel
import android.util.Log

/**
 * Allwinner ROMs (the Metronic Vizyo included) run AWBMS, a background manager that silently drops
 * `startService` calls from apps outside its whitelist. Its user whitelist lives in memory only, so the hub
 * re-adds itself at each process start, before starting [HubService]. No-op on any other device.
 * See docs/DEVICE.md and ADR-010.
 */
internal object AwbmsWhitelist {
    private const val TAG = "VizyoHub"
    private const val SERVICE = "background"
    private const val DESCRIPTOR = "android.aw.IBackgroundManager"
    private const val TRANSACTION_SET_USER_WHITELIST = 4

    fun add(packageName: String): Boolean {
        val binder = backgroundService() ?: return false
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(DESCRIPTOR)
            data.writeStringList(listOf(packageName))
            binder.transact(TRANSACTION_SET_USER_WHITELIST, data, reply, 0)
            reply.readException()
            Log.i(TAG, "AWBMS user whitelist set")
            true
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            Log.w(TAG, "AWBMS whitelist failed", e)
            false
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    @SuppressLint("PrivateApi", "DiscouragedPrivateApi")
    private fun backgroundService(): IBinder? =
        runCatching {
            Class
                .forName("android.os.ServiceManager")
                .getMethod("getService", String::class.java)
                .invoke(null, SERVICE) as IBinder?
        }.getOrNull()
}
