package dev.vizyovoice.adapters.http

import dev.vizyovoice.contracts.Api
import dev.vizyovoice.contracts.ErrorDto
import dev.vizyovoice.domain.model.Limits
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
 * @property publicGuards applied to every request, pairing and unknown paths included, before routing.
 * @property protectedGuards applied after the public ones to every business route (not pairing): bearer token check.
 */
data class HttpSecurity(
    val publicGuards: List<RequestGuard> = emptyList(),
    val protectedGuards: List<RequestGuard> = emptyList(),
) {
    companion object {
        /** No security (tests, local experiments). */
        val NONE = HttpSecurity()

        /**
         * Production: LAN only, 10 req/s per client, bodies up to 16 KB (a photo for the screen up to its own bound),
         * bearer token on everything but pairing.
         */
        fun standard(pairing: dev.vizyovoice.domain.port.inbound.PairDevice) =
            HttpSecurity(
                publicGuards =
                    listOf(
                        PrivateNetworkGuard(),
                        RateLimitGuard(),
                        BodySizeGuard(allowances = mapOf(Api.DISPLAY_PHOTO to Limits.MAX_PHOTO_BYTES + PHOTO_SLACK_BYTES)),
                    ),
                protectedGuards = listOf(BearerGuard(pairing)),
            )
    }
}

/** Over the domain bound, so an image a few bytes too large gets the clear French error, not a bare 413. */
private const val PHOTO_SLACK_BYTES = 64L * 1024
