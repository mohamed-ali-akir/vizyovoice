package dev.vizyovoice.remote.data

/** Simple exponential backoff for the event stream: 1 s, 2 s, 4 s… capped at 30 s. */
object Backoff {
    const val INITIAL_MS = 1_000L
    const val MAX_MS = 30_000L
    private const val MAX_SHIFT = 5

    fun delayFor(attempt: Int): Long = (INITIAL_MS shl attempt.coerceIn(0, MAX_SHIFT)).coerceAtMost(MAX_MS)
}
