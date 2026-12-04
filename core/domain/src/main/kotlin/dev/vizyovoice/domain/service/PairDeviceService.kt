package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Limits
import dev.vizyovoice.domain.model.PairedDevice
import dev.vizyovoice.domain.model.PairingChallenge
import dev.vizyovoice.domain.model.PairingState
import dev.vizyovoice.domain.port.inbound.PairDevice
import dev.vizyovoice.domain.port.outbound.Clock
import dev.vizyovoice.domain.port.outbound.SecretGenerator
import dev.vizyovoice.domain.port.outbound.StoragePort
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * [startPairing] is called by the projector UI only (never exposed over HTTP), so a remote client cannot mint
 * challenges to reset the attempt counter. The UI hides the PIN once [PairingChallenge.expiresAtMillis] is past.
 *
 * PIN pairing: the projector shows a 6-digit PIN valid 2 minutes; a correct PIN yields a random 256-bit
 * bearer token. Only its SHA-256 is stored. Five wrong PINs burn the challenge.
 */
class PairDeviceService(
    private val storage: StoragePort,
    private val clock: Clock,
    private val secrets: SecretGenerator,
) : PairDevice {
    private val mutex = Mutex()
    private val current = MutableStateFlow<PairingState>(PairingState.Idle)
    private var failedAttempts = 0
    private var knownHashes: Set<String>? = null

    override val state: StateFlow<PairingState> = current.asStateFlow()

    override suspend fun startPairing(): PairingChallenge =
        mutex.withLock {
            failedAttempts = 0
            PairingChallenge(secrets.pin(Limits.PIN_LENGTH), clock.nowMillis() + Limits.PIN_VALIDITY_MILLIS)
                .also { current.value = PairingState.Showing(it) }
        }

    // Lock-free on purpose (UI disposal cannot suspend). pair() never writes Showing, so a cancelled PIN can
    // never come back; an attempt already past its PIN check when this runs may still complete.
    override fun cancelPairing() {
        current.value = PairingState.Idle
    }

    override suspend fun pair(
        pin: String,
        deviceName: String,
    ): Outcome<String> =
        mutex.withLock {
            val active =
                (current.value as? PairingState.Showing)?.challenge
                    ?: return@withLock Outcome.Failure(DomainError.NoPairingInProgress)
            if (clock.nowMillis() > active.expiresAtMillis) {
                current.value = PairingState.Idle
                return@withLock Outcome.Failure(DomainError.PinExpired)
            }
            if (!constantTimeEquals(pin.trim(), active.pin)) {
                failedAttempts++
                if (failedAttempts >= Limits.MAX_PIN_ATTEMPTS) {
                    current.value = PairingState.Locked
                    return@withLock Outcome.Failure(DomainError.PairingLocked)
                }
                return@withLock Outcome.Failure(DomainError.InvalidPin)
            }
            val token = secrets.token(Limits.TOKEN_BYTES)
            val device = PairedDevice(cleanName(deviceName), sha256(token), clock.nowMillis())
            if (!safely(false) { storage.savePairedDevice(device).let { true } }) {
                return@withLock Outcome.Failure(DomainError.StorageUnavailable)
            }
            // Extend the cache only if it was loaded: calling hashes() here would cache an empty set on a read error.
            knownHashes = knownHashes?.plus(device.tokenHash)
            current.value = PairingState.Paired
            Outcome.Success(token)
        }

    override suspend fun isAuthorized(token: String): Boolean {
        if (token.isBlank()) return false
        val hash = sha256(token)
        return mutex.withLock { hash in hashes() }
    }

    /** Cached token hashes. A failed read is not cached, so a transient storage error does not lock phones out. */
    private suspend fun hashes(): Set<String> {
        knownHashes?.let { return it }
        val devices = safely<List<PairedDevice>?>(null) { storage.pairedDevices() } ?: return emptySet()
        return devices.map { it.tokenHash }.toSet().also { knownHashes = it }
    }

    private fun cleanName(raw: String): String = raw.trim().take(MAX_NAME).ifEmpty { "Téléphone" }

    private companion object {
        const val MAX_NAME = 40
    }
}

internal fun sha256(value: String): String =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }

private fun constantTimeEquals(
    a: String,
    b: String,
): Boolean = MessageDigest.isEqual(a.toByteArray(), b.toByteArray())

/** Production secrets: [SecureRandom] digits for the PIN, hex-encoded random bytes for the token. */
class SecureSecretGenerator(
    private val random: SecureRandom = SecureRandom(),
) : SecretGenerator {
    override fun pin(length: Int): String = buildString { repeat(length) { append(random.nextInt(DIGITS)) } }

    override fun token(bytes: Int): String = ByteArray(bytes).also(random::nextBytes).joinToString("") { "%02x".format(it) }

    private companion object {
        const val DIGITS = 10
    }
}
