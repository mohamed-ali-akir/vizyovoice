package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.Limits
import dev.vizyovoice.domain.port.outbound.Clock
import dev.vizyovoice.domain.port.outbound.DebugBridgePort
import dev.vizyovoice.domain.port.outbound.OverlayPort
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What one [DebugBridgeGuard.check] did, for logs and tests. */
enum class GuardEvent {
    CLOSED,
    OPEN_WARNED,
    OPEN_QUIET,
    CLOSED_AUTOMATICALLY,

    /** The setting could not be read: nothing changed. */
    UNKNOWN,
}

/**
 * Keeps network ADB from staying open. Called every minute by the hub: while ADB is open it reminds the
 * family on screen, and closes it after [autoOffMinutes] when the hub has the permission to (0 = never).
 * Also serves "coupe le débogage".
 */
class DebugBridgeGuard(
    private val bridge: DebugBridgePort,
    private val overlay: OverlayPort,
    private val clock: Clock,
    private val autoOffMinutes: suspend () -> Int = { Limits.DEFAULT_DEBUG_AUTO_OFF_MINUTES },
) : AssistantActions {
    private var openedAt: Long? = null
    private var warnedAt: Long? = null

    /** Length of a maintenance window opened by [Command.OpenDebugging]; replaces the setting until ADB closes. */
    private var windowMinutes: Int? = null

    /** The minute tick and the commands run on different coroutines: one lock over the bridge and the state. */
    private val lock = Mutex()

    suspend fun check(): GuardEvent = lock.withLock { checkLocked() }

    private suspend fun checkLocked(): GuardEvent =
        // An unreadable setting keeps the current countdown: neither "closed" nor a fresh start.
        when (safely<Boolean?>(null) { bridge.isOpen() }) {
            null -> GuardEvent.UNKNOWN
            false -> GuardEvent.CLOSED.also { reset() }
            true -> whileOpen()
        }

    private suspend fun whileOpen(): GuardEvent {
        val now = clock.nowMillis()
        val since = openedAt ?: now.also { openedAt = it }
        val limit =
            windowMinutes ?: safely(Limits.DEFAULT_DEBUG_AUTO_OFF_MINUTES) { autoOffMinutes() }.coerceIn(Limits.DEBUG_AUTO_OFF_MINUTES)
        val canClose = safely(false) { bridge.canClose() }
        val due = limit > 0 && now - since >= limit * MINUTE
        if (due && canClose && safely(false) { bridge.close() }) {
            reset()
            safely(Unit) { overlay.show(AUTO_CLOSED) }
            return GuardEvent.CLOSED_AUTOMATICALLY
        }
        val lastWarning = warnedAt
        if (lastWarning != null && now - lastWarning < Limits.DEBUG_WARNING_INTERVAL_MINUTES * MINUTE) return GuardEvent.OPEN_QUIET
        warnedAt = now
        safely(Unit) { overlay.show(warning(limit, canClose, now - since)) }
        return GuardEvent.OPEN_WARNED
    }

    override suspend fun run(command: Command): Outcome<String>? =
        when (command) {
            is Command.DisableDebugging -> lock.withLock { disable() }
            is Command.OpenDebugging -> lock.withLock { openFor(command.minutes) }
            else -> null
        }

    /** A failed read never claims "already closed": closing is attempted anyway. */
    private suspend fun disable(): Outcome<String> =
        when {
            safely<Boolean?>(null) { bridge.isOpen() } == false -> Outcome.Success("Débogage ADB déjà coupé")
            !safely(false) { bridge.canClose() } -> Outcome.Failure(DomainError.DebugBridgeLocked)
            safely(false) { bridge.close() } -> Outcome.Success("Débogage ADB coupé").also { reset() }
            else -> Outcome.Failure(DomainError.ExecutionFailed("coupure du débogage ADB"))
        }

    private suspend fun openFor(minutes: Int): Outcome<String> {
        if (!safely(false) { bridge.canClose() }) return Outcome.Failure(DomainError.DebugBridgeLocked)
        if (!safely(false) { bridge.open() }) return Outcome.Failure(DomainError.ExecutionFailed("ouverture du débogage ADB"))
        openedAt = clock.nowMillis()
        warnedAt = null
        windowMinutes = minutes
        return Outcome.Success("Débogage ADB ouvert pour $minutes min (maintenance)")
    }

    private fun reset() {
        openedAt = null
        warnedAt = null
        windowMinutes = null
    }

    private fun warning(
        limit: Int,
        canClose: Boolean,
        openFor: Long,
    ): String =
        if (limit > 0 && canClose) {
            val left = ((limit * MINUTE - openFor + MINUTE - 1) / MINUTE).coerceAtLeast(1)
            "$OPEN : coupure automatique dans $left min"
        } else {
            "$OPEN : coupez-le dans les options pour les développeurs"
        }

    private companion object {
        const val MINUTE = 60_000L
        const val OPEN = "Débogage ADB ouvert à tout le Wi-Fi"
        const val AUTO_CLOSED = "Débogage ADB coupé automatiquement (sécurité)"
    }
}
