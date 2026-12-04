package dev.vizyovoice.remote.data

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import dev.vizyovoice.contracts.Api
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import java.net.InetAddress
import kotlin.coroutines.resume

/** A VizyoHub found on the network. */
data class DiscoveredProjector(
    val name: String,
    val address: ProjectorAddress,
)

/** Finds projectors on the local network. */
fun interface ProjectorDiscovery {
    /**
     * Emits the up-to-date list of resolved projectors while collected.
     * Fails with [DiscoveryFailedException] when the platform refuses to start the discovery.
     */
    fun discover(): Flow<List<DiscoveredProjector>>
}

class DiscoveryFailedException(
    val errorCode: Int,
) : IllegalStateException("NSD discovery failed: $errorCode")

/**
 * mDNS discovery of `_vizyo._tcp.` with [NsdManager].
 * Callbacks only push events into a channel; a single coroutine handles them in order,
 * so the legacy resolver (one resolution at a time) never sees two concurrent requests.
 */
class NsdDiscovery(
    context: Context,
) : ProjectorDiscovery {
    private val appContext = context.applicationContext
    private val nsd = appContext.getSystemService(NsdManager::class.java)
    private val wifi = appContext.getSystemService(WifiManager::class.java)

    private sealed interface NsdEvent {
        data class Found(
            val info: NsdServiceInfo,
        ) : NsdEvent

        data class Lost(
            val name: String,
        ) : NsdEvent
    }

    override fun discover(): Flow<List<DiscoveredProjector>> =
        callbackFlow {
            val events = Channel<NsdEvent>(Channel.UNLIMITED)
            val found = LinkedHashMap<String, DiscoveredProjector>()
            // Some devices filter multicast packets unless an app holds this lock.
            val lock = wifi?.createMulticastLock("vizyo-discovery")?.apply { setReferenceCounted(false) }
            lock?.acquire()

            val listener =
                object : NsdManager.DiscoveryListener {
                    override fun onDiscoveryStarted(serviceType: String) = Unit

                    override fun onDiscoveryStopped(serviceType: String) = Unit

                    override fun onStartDiscoveryFailed(
                        serviceType: String,
                        errorCode: Int,
                    ) {
                        close(DiscoveryFailedException(errorCode))
                    }

                    override fun onStopDiscoveryFailed(
                        serviceType: String,
                        errorCode: Int,
                    ) = Unit

                    override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                        events.trySend(NsdEvent.Found(serviceInfo))
                    }

                    override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                        events.trySend(NsdEvent.Lost(serviceInfo.serviceName))
                    }
                }

            launch {
                for (event in events) {
                    when (event) {
                        is NsdEvent.Found -> resolve(event.info)?.let { found[it.name] = it }
                        is NsdEvent.Lost -> found.remove(event.name)
                    }
                    send(found.values.toList())
                }
            }

            send(emptyList())
            nsd.discoverServices(Api.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)

            awaitClose {
                events.close()
                try {
                    nsd.stopServiceDiscovery(listener)
                } catch (_: IllegalArgumentException) {
                    // Discovery never started (start failure): nothing to stop.
                }
                lock?.release()
            }
        }

    private suspend fun resolve(info: NsdServiceInfo): DiscoveredProjector? =
        withTimeoutOrNull(RESOLVE_TIMEOUT_MS) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) resolveApi34(info) else resolveLegacy(info)
        }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private suspend fun resolveApi34(info: NsdServiceInfo): DiscoveredProjector? {
        var callback: NsdManager.ServiceInfoCallback? = null
        try {
            return suspendCancellableCoroutine { continuation ->
                val registered =
                    object : NsdManager.ServiceInfoCallback {
                        override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
                            callback = null
                            if (continuation.isActive) continuation.resume(null)
                        }

                        override fun onServiceUpdated(serviceInfo: NsdServiceInfo) {
                            val host = pickHost(serviceInfo.hostAddresses) ?: return
                            if (continuation.isActive) continuation.resume(projectorOf(serviceInfo, host))
                        }

                        override fun onServiceLost() = Unit

                        override fun onServiceInfoCallbackUnregistered() = Unit
                    }
                callback = registered
                nsd.registerServiceInfoCallback(info, ContextCompat.getMainExecutor(appContext), registered)
            }
        } finally {
            callback?.let { registered ->
                try {
                    nsd.unregisterServiceInfoCallback(registered)
                } catch (_: IllegalArgumentException) {
                    // Already unregistered by the system.
                }
            }
        }
    }

    // resolveService is deprecated since API 34 but is the only resolver below it.
    @Suppress("DEPRECATION")
    private suspend fun resolveLegacy(info: NsdServiceInfo): DiscoveredProjector? =
        suspendCancellableCoroutine { continuation ->
            nsd.resolveService(
                info,
                object : NsdManager.ResolveListener {
                    override fun onResolveFailed(
                        serviceInfo: NsdServiceInfo,
                        errorCode: Int,
                    ) {
                        if (continuation.isActive) continuation.resume(null)
                    }

                    override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                        val host = serviceInfo.host?.let { pickHost(listOf(it)) }
                        if (continuation.isActive) continuation.resume(host?.let { projectorOf(serviceInfo, it) })
                    }
                },
            )
        }

    private fun projectorOf(
        info: NsdServiceInfo,
        host: String,
    ): DiscoveredProjector = DiscoveredProjector(name = info.serviceName, address = ProjectorAddress(host, info.port))

    /** Prefers IPv4: an IPv6 link-local address needs a zone id that a URL cannot carry simply. */
    private fun pickHost(addresses: List<InetAddress>): String? {
        val chosen = addresses.firstOrNull { it is Inet4Address } ?: addresses.firstOrNull()
        return chosen?.hostAddress?.substringBefore('%')
    }

    private companion object {
        const val RESOLVE_TIMEOUT_MS = 5_000L
    }
}
