package dev.vizyovoice.adapters.http

import dev.vizyovoice.contracts.ErrorDto
import dev.vizyovoice.domain.port.inbound.PairDevice
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.origin
import io.ktor.server.request.contentLength
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.response.header
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

/** Socket peer address (never X-Forwarded-For: the hub sits on the LAN, no proxy is trusted). */
internal val defaultRemote: (ApplicationCall) -> String = { it.request.origin.remoteAddress }

/** Refuses any client outside private, loopback or link-local ranges. */
class PrivateNetworkGuard(
    private val remote: (ApplicationCall) -> String = defaultRemote,
) : RequestGuard {
    override suspend fun check(call: ApplicationCall): GuardResult =
        if (isPrivate(remote(call))) {
            GuardResult.Allowed
        } else {
            GuardResult.Rejected(HttpStatusCode.Forbidden, ErrorDto("forbidden_network", "Accès réservé au réseau local."))
        }

    companion object {
        private val IPV4 = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")

        /** Only IP literals are parsed (no DNS lookup); "localhost" is the test/loopback alias. */
        fun isPrivate(host: String): Boolean {
            val literal = host.removePrefix("[").removeSuffix("]").substringBefore('%')
            if (literal == "localhost") return true
            if (!IPV4.matches(literal) && !literal.contains(':')) return false
            val address = runCatching { InetAddress.getByName(literal) }.getOrNull() ?: return false
            return when (address) {
                is Inet4Address -> address.isSiteLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress
                is Inet6Address -> address.isLoopbackAddress || address.isLinkLocalAddress || isUniqueLocal(address)
                else -> false
            }
        }

        private fun isUniqueLocal(address: Inet6Address): Boolean = (address.address[0].toInt() and ULA_MASK) == ULA_PREFIX

        private const val ULA_MASK = 0xFE
        private const val ULA_PREFIX = 0xFC
    }
}

/**
 * Sliding one-second window: at most [maxPerSecond] requests per client. IPv6 clients are grouped by /64 prefix
 * (one host can own a whole /64). At most [maxClients] windows are kept: idle ones are purged first, then the
 * least recently seen client is forgotten, never one that keeps knocking.
 */
class RateLimitGuard(
    private val maxPerSecond: Int = DEFAULT_MAX,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val remote: (ApplicationCall) -> String = defaultRemote,
    private val maxClients: Int = DEFAULT_MAX_CLIENTS,
) : RequestGuard {
    private val windows = LinkedHashMap<String, ArrayDeque<Long>>(INITIAL_CAPACITY, LOAD_FACTOR, true)

    override suspend fun check(call: ApplicationCall): GuardResult {
        if (allow(remote(call))) return GuardResult.Allowed
        call.response.header(HttpHeaders.RetryAfter, "1")
        return GuardResult.Rejected(
            HttpStatusCode.TooManyRequests,
            ErrorDto("rate_limited", "Trop de requêtes : réessayez dans un instant."),
        )
    }

    @Synchronized
    internal fun allow(client: String): Boolean {
        val now = nowMillis()
        val window = windows.getOrPut(clientKey(client)) { ArrayDeque() }
        while (window.isNotEmpty() && now - window.first() >= WINDOW_MILLIS) window.removeFirst()
        if (window.size >= maxPerSecond) return false
        window.addLast(now)
        if (windows.size > maxClients) {
            windows.values.removeAll { it.isEmpty() || now - it.last() >= WINDOW_MILLIS }
            val excess = windows.keys.take((windows.size - maxClients).coerceAtLeast(0))
            excess.forEach(windows::remove)
        }
        return true
    }

    companion object {
        private const val DEFAULT_MAX = 10
        private const val WINDOW_MILLIS = 1_000L
        private const val DEFAULT_MAX_CLIENTS = 256
        private const val INITIAL_CAPACITY = 16
        private const val LOAD_FACTOR = 0.75f
        private const val IPV6_PREFIX_BYTES = 8

        /** Rate-limit bucket of a peer address: the address itself, or its /64 prefix for IPv6. */
        internal fun clientKey(host: String): String {
            val literal = host.removePrefix("[").removeSuffix("]").substringBefore('%')
            if (!literal.contains(':')) return literal
            return when (val address = runCatching { InetAddress.getByName(literal) }.getOrNull()) {
                is Inet6Address -> address.address.take(IPV6_PREFIX_BYTES).joinToString("") { "%02x".format(it) } + "/64"
                is Inet4Address -> address.hostAddress
                else -> literal
            }
        }
    }
}

/**
 * Refuses bodies over [maxBytes] before anything reads them: the projector has 1 GB of RAM, and the JSON
 * deserializer would buffer a 300 MB pairing request whole. A POST, PUT or PATCH without Content-Length
 * (chunked body) is refused too, since its size cannot be checked up front; an empty body sends `Content-Length: 0`.
 */
class BodySizeGuard(
    private val maxBytes: Long = DEFAULT_MAX_BYTES,
    /** Larger bounds for a few exact paths (the photo sent to the screen). */
    private val allowances: Map<String, Long> = emptyMap(),
) : RequestGuard {
    override suspend fun check(call: ApplicationCall): GuardResult {
        val length = call.request.contentLength()
        val limit = allowances[call.request.path()] ?: maxBytes
        val tooLarge = if (length != null) length > limit else call.request.httpMethod in METHODS_WITH_BODY
        return if (tooLarge) {
            GuardResult.Rejected(HttpStatusCode.PayloadTooLarge, ErrorDto("payload_too_large", "Requête trop volumineuse."))
        } else {
            GuardResult.Allowed
        }
    }

    companion object {
        const val DEFAULT_MAX_BYTES = 16L * 1024
        private val METHODS_WITH_BODY = setOf(HttpMethod.Post, HttpMethod.Put, HttpMethod.Patch)
    }
}

/** `Authorization: Bearer <token>` checked against paired devices. The token is never logged nor echoed. */
class BearerGuard(
    private val pairing: PairDevice,
) : RequestGuard {
    override suspend fun check(call: ApplicationCall): GuardResult {
        val header = call.request.headers[HttpHeaders.Authorization].orEmpty()
        val token =
            header
                .takeIf { it.startsWith(PREFIX, ignoreCase = true) }
                ?.substring(PREFIX.length)
                ?.trim()
                .orEmpty()
        if (token.isNotEmpty() && pairing.isAuthorized(token)) return GuardResult.Allowed
        call.response.header(HttpHeaders.WWWAuthenticate, "Bearer")
        return GuardResult.Rejected(
            HttpStatusCode.Unauthorized,
            ErrorDto("unauthorized", "Téléphone non appairé : saisissez le code affiché sur le projecteur."),
        )
    }

    private companion object {
        const val PREFIX = "Bearer "
    }
}
