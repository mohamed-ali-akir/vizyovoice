package dev.vizyovoice.domain.service

import kotlin.coroutines.cancellation.CancellationException

/**
 * Adapters must not break the use cases: an unexpected infrastructure exception becomes a fallback value,
 * which the caller turns into a business error. Coroutine cancellation is always propagated.
 */
@Suppress("TooGenericExceptionCaught", "SwallowedException")
internal suspend inline fun <T> safely(
    fallback: T,
    block: suspend () -> T,
): T =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        fallback
    }
