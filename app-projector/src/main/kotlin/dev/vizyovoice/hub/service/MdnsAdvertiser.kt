package dev.vizyovoice.hub.service

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import dev.vizyovoice.contracts.Api

/** Announces the hub as `_vizyo._tcp` so the phone finds it without typing an IP address. */
class MdnsAdvertiser(
    context: Context,
) {
    private val nsd = context.getSystemService(NsdManager::class.java)
    private var listener: NsdManager.RegistrationListener? = null

    @Synchronized
    fun start() {
        if (listener != null) return
        val info =
            NsdServiceInfo().apply {
                serviceName = Api.SERVICE_NAME
                serviceType = Api.SERVICE_TYPE
                port = Api.DEFAULT_PORT
            }
        listener =
            object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(info: NsdServiceInfo) {
                    Log.i(TAG, "mDNS registered as ${info.serviceName}")
                }

                override fun onRegistrationFailed(
                    info: NsdServiceInfo,
                    errorCode: Int,
                ) {
                    Log.w(TAG, "mDNS registration failed: $errorCode")
                    // Allow the next start() (e.g. when the Wi-Fi comes back) to try again.
                    clear(this)
                }

                override fun onServiceUnregistered(info: NsdServiceInfo) = Unit

                override fun onUnregistrationFailed(
                    info: NsdServiceInfo,
                    errorCode: Int,
                ) = Unit
            }.also { nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, it) }
    }

    @Synchronized
    fun stop() {
        listener?.let { l -> runCatching { nsd.unregisterService(l) }.onFailure { /* not registered */ } }
        listener = null
    }

    @Synchronized
    private fun clear(failed: NsdManager.RegistrationListener) {
        if (listener === failed) listener = null
    }

    private companion object {
        const val TAG = "VizyoHub"
    }
}
