package dev.vizyovoice.hub.ui

import java.net.Inet4Address
import java.net.NetworkInterface

/** First site-local IPv4 of the device (the address the phone must reach). */
object LocalAddress {
    fun ipv4(): String? =
        runCatching {
            NetworkInterface
                .getNetworkInterfaces()
                .asSequence()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.asSequence() }
                .filterIsInstance<Inet4Address>()
                .firstOrNull { it.isSiteLocalAddress }
                ?.hostAddress
        }.getOrNull()
}
