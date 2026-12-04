package dev.vizyovoice.adapters.android

import dev.vizyovoice.domain.port.outbound.TimerPort

/** Placeholder until the accessibility-based sleep timer (J8): reports the action as unavailable. */
class UnavailableSleepTimer : TimerPort {
    override suspend fun schedule(minutes: Int): Boolean = false
}
