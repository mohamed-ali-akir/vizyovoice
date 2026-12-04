package dev.vizyovoice.adapters.http

import dev.vizyovoice.contracts.ErrorDto
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall

/**
 * Extension point for request security. Guards run in order before a route handler (and before a
 * WebSocket upgrade); the first rejection answers the call.
 */
fun interface RequestGuard {
    suspend fun check(call: ApplicationCall): GuardResult
}

sealed interface GuardResult {
    data object Allowed : GuardResult

    data class Rejected(
        val status: HttpStatusCode,
        val error: ErrorDto,
    ) : GuardResult
}

/**
 * @property publicGuards applied to every route, including pairing.
 * @property protectedGuards applied to every route except pairing (bearer token check).
 */
data class HttpSecurity(
    val publicGuards: List<RequestGuard> = emptyList(),
    val protectedGuards: List<RequestGuard> = emptyList(),
) {
    companion object {
        /** No security (tests, local experiments). */
        val NONE = HttpSecurity()

        /** Production: LAN only, 10 req/s per client, bearer token on everything but pairing. */
        fun standard(pairing: dev.vizyovoice.domain.port.inbound.PairDevice) =
            HttpSecurity(
                publicGuards = listOf(PrivateNetworkGuard(), RateLimitGuard()),
                protectedGuards = listOf(BearerGuard(pairing)),
            )
    }
}
