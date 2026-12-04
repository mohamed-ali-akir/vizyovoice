package dev.vizyovoice.adapters.android

import dev.vizyovoice.domain.port.outbound.TimerPort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Sleep timer: after [minutes], runs [beforeLock] (pause the media) then locks the screen through
 * [SleepAccessibilityService]. A new timer replaces the previous one. Full power-off needs system rights.
 */
class AccessibilitySleepTimer(
    private val scope: CoroutineScope,
    private val beforeLock: suspend () -> Unit = {},
    private val isAvailable: () -> Boolean = { SleepAccessibilityService.isConnected },
    private val lock: () -> Boolean = { SleepAccessibilityService.lockScreen() },
) : TimerPort {
    private val lockObject = Any()
    private var pending: Job? = null

    override suspend fun schedule(minutes: Int): Boolean {
        if (!isAvailable()) return false
        synchronized(lockObject) {
            pending?.cancel()
            pending =
                scope.launch {
                    delay(minutes * MILLIS_PER_MINUTE)
                    runCatching { beforeLock() }
                    lock()
                }
        }
        return true
    }

    private companion object {
        const val MILLIS_PER_MINUTE = 60_000L
    }
}
