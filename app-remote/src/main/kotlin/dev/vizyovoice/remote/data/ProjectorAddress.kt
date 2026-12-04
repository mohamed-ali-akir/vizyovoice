package dev.vizyovoice.remote.data

import dev.vizyovoice.contracts.Api

/** Where VizyoHub listens on the local network. */
data class ProjectorAddress(
    val host: String,
    val port: Int = Api.DEFAULT_PORT,
) {
    private val hostForUrl: String get() = if (':' in host) "[$host]" else host

    val baseUrl: String get() = "http://$hostForUrl:$port"

    val webSocketUrl: String get() = "ws://$hostForUrl:$port"

    /** Display form, also the format accepted by [parse]. */
    override fun toString(): String = "$hostForUrl:$port"

    companion object {
        private const val MAX_PORT = 65_535
        private const val IPV4_PARTS = 4
        private const val MAX_OCTET = 255
        private const val MAX_OCTET_DIGITS = 3
        private const val MAX_PORT_DIGITS = 5
        private const val IPV6_GROUPS = 8
        private const val MAX_GROUP_DIGITS = 4
        private val HEX_GROUP = Regex("^[0-9A-Fa-f]{1,$MAX_GROUP_DIGITS}$")
        private val HOST_NAME = Regex("^[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?(\\.[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?)*$")

        /**
         * Parses a manual entry such as `192.168.1.50:8765`, `192.168.1.50`, `vizyo.local:8765`,
         * `[fe80::1]:8765` or `http://192.168.1.50:8765/`. Returns null when the entry is not usable.
         */
        fun parse(input: String): ProjectorAddress? {
            val raw =
                input
                    .trim()
                    .removePrefix("http://")
                    .removeSuffix("/")
            if (raw.isEmpty() || raw.any { it.isWhitespace() || it == '/' }) return null
            return when {
                raw.startsWith("[") -> parseBracketedIpv6(raw)
                raw.count { it == ':' } > 1 -> raw.takeIf(::isValidIpv6)?.let { ProjectorAddress(it) }
                else -> parseHostAndPort(raw)
            }
        }

        private fun parseBracketedIpv6(raw: String): ProjectorAddress? {
            val end = raw.indexOf(']')
            if (end < 0) return null
            val host = raw.substring(1, end)
            if (!isValidIpv6(host)) return null
            val rest = raw.substring(end + 1)
            return when {
                rest.isEmpty() -> ProjectorAddress(host)
                rest.startsWith(":") -> parsePort(rest.drop(1))?.let { ProjectorAddress(host, it) }
                else -> null
            }
        }

        private fun parseHostAndPort(raw: String): ProjectorAddress? {
            val host = raw.substringBefore(':')
            val port = if (':' in raw) parsePort(raw.substringAfter(':')) ?: return null else Api.DEFAULT_PORT
            return ProjectorAddress(host, port).takeIf { isValidHost(host) }
        }

        private fun parsePort(text: String): Int? =
            text
                .takeIf { it.isNotEmpty() && it.all(Char::isDigit) && it.length <= MAX_PORT_DIGITS }
                ?.toInt()
                ?.takeIf { it in 1..MAX_PORT }

        private fun isValidHost(host: String): Boolean {
            if (!HOST_NAME.matches(host)) return false
            val looksNumeric = host.all { it.isDigit() || it == '.' }
            if (!looksNumeric) return true
            return isValidIpv4(host)
        }

        private fun isValidIpv4(host: String): Boolean {
            val parts = host.split('.')
            return parts.size == IPV4_PARTS &&
                parts.all { it.isNotEmpty() && it.length <= MAX_OCTET_DIGITS && it.all(Char::isDigit) && it.toInt() <= MAX_OCTET }
        }

        /** RFC 4291 text form: up to 8 hex groups, one "::" at most, optional trailing IPv4. */
        private fun isValidIpv6(host: String): Boolean {
            val compressed = host.indexOf("::")
            if (host.isEmpty() || (compressed >= 0 && host.indexOf("::", compressed + 1) >= 0)) return false
            val groups = host.split(':')
            val last = groups.last()
            val trailingIpv4 = '.' in last
            if (trailingIpv4 && !isValidIpv4(last)) return false
            val hexGroups = if (trailingIpv4) groups.dropLast(1) else groups
            val nonEmpty = hexGroups.filter { it.isNotEmpty() }
            if (!nonEmpty.all { HEX_GROUP.matches(it) }) return false
            val width = nonEmpty.size + if (trailingIpv4) 2 else 0
            return if (compressed >= 0) width < IPV6_GROUPS else width == IPV6_GROUPS && nonEmpty.size == hexGroups.size
        }
    }
}

/** A paired projector. [toString] hides the token so it can never end up in a log. */
data class Pairing(
    val address: ProjectorAddress,
    val token: String,
) {
    override fun toString(): String = "Pairing(address=$address, token=***)"
}
