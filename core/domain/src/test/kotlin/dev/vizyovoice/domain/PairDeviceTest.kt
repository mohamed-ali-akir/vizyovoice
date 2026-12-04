package dev.vizyovoice.domain

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.error.errorOrNull
import dev.vizyovoice.domain.error.getOrNull
import dev.vizyovoice.domain.model.PairingState
import dev.vizyovoice.domain.service.PairDeviceService
import dev.vizyovoice.domain.service.SecureSecretGenerator
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldMatch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class PairDeviceTest {
    private val storage = InMemoryStorage()
    private val clock = FakeClock()
    private val secrets = FixedSecrets(pin = "482913", token = "f".repeat(64))
    private val pairing = PairDeviceService(storage, clock, secrets)

    @Test
    fun `correct PIN yields the token, stores only its hash and clears the PIN`() =
        runTest {
            val challenge = pairing.startPairing()
            challenge.pin shouldBe "482913"
            challenge.expiresAtMillis shouldBe clock.now + 120_000
            pairing.state.value shouldBe PairingState.Showing(challenge)

            val token = pairing.pair("482913", "Pixel de Mohamed").getOrNull()

            token shouldBe "f".repeat(64)
            storage.devices.single().name shouldBe "Pixel de Mohamed"
            storage.devices.single().tokenHash shouldNotBe token
            storage.devices.single().tokenHash shouldMatch Regex("[0-9a-f]{64}")
            pairing.state.value shouldBe PairingState.Paired
            pairing.isAuthorized(token!!) shouldBe true
            pairing.isAuthorized("0".repeat(64)) shouldBe false
            pairing.isAuthorized("  ") shouldBe false
        }

    @Test
    fun `PIN is single use`() =
        runTest {
            pairing.startPairing()
            pairing.pair("482913", "a").shouldNotBeNull()
            pairing.pair("482913", "b").errorOrNull() shouldBe DomainError.NoPairingInProgress
        }

    @Test
    fun `no pairing in progress`() =
        runTest {
            pairing.pair("000000", "x").errorOrNull() shouldBe DomainError.NoPairingInProgress
        }

    @Test
    fun `PIN expires after 2 minutes`() =
        runTest {
            pairing.startPairing()
            clock.now += 120_000
            (pairing.pair("482913", "x") is Outcome.Success) shouldBe true

            pairing.startPairing()
            clock.now += 120_001
            pairing.pair("482913", "x").errorOrNull() shouldBe DomainError.PinExpired
            pairing.state.value shouldBe PairingState.Idle
        }

    @Test
    fun `five wrong PINs burn the challenge`() =
        runTest {
            pairing.startPairing()
            repeat(4) { pairing.pair("000000", "x").errorOrNull() shouldBe DomainError.InvalidPin }
            pairing.pair("000000", "x").errorOrNull() shouldBe DomainError.PairingLocked
            pairing.state.value shouldBe PairingState.Locked
            pairing.pair("482913", "x").errorOrNull() shouldBe DomainError.NoPairingInProgress
        }

    @Test
    fun `leaving the pairing screen cancels the PIN`() =
        runTest {
            pairing.state.value shouldBe PairingState.Idle
            pairing.startPairing()
            pairing.cancelPairing()
            pairing.state.value shouldBe PairingState.Idle
            pairing.pair("482913", "x").errorOrNull() shouldBe DomainError.NoPairingInProgress
            storage.devices.size shouldBe 0
        }

    @Test
    fun `a new PIN after a burned one can be used`() =
        runTest {
            pairing.startPairing()
            repeat(5) { pairing.pair("000000", "x") }
            pairing.startPairing()
            (pairing.state.value is PairingState.Showing) shouldBe true
            (pairing.pair("482913", "x") is Outcome.Success) shouldBe true
        }

    @Test
    fun `a new challenge resets the attempt counter`() =
        runTest {
            pairing.startPairing()
            repeat(4) { pairing.pair("000000", "x") }
            pairing.startPairing()
            pairing.pair("000000", "x").errorOrNull() shouldBe DomainError.InvalidPin
        }

    @Test
    fun `blank device name gets a default and long names are cut`() =
        runTest {
            pairing.startPairing()
            pairing.pair(" 482913 ", "   ")
            storage.devices.last().name shouldBe "Téléphone"
            secrets.token = "e".repeat(64)
            pairing.startPairing()
            pairing.pair("482913", "n".repeat(60))
            storage.devices
                .last()
                .name.length shouldBe 40
        }

    @Test
    fun `devices paired before a restart stay authorized`() =
        runTest {
            pairing.startPairing()
            val token = pairing.pair("482913", "x").getOrNull()!!
            val afterRestart = PairDeviceService(storage, clock, secrets)
            afterRestart.isAuthorized(token) shouldBe true
        }

    @Test
    fun `a transient storage read error does not lock paired phones out`() =
        runTest {
            pairing.startPairing()
            val token = pairing.pair("482913", "x").getOrNull()!!
            storage.failReads = 1
            val afterRestart = PairDeviceService(storage, clock, secrets)
            afterRestart.isAuthorized(token) shouldBe false
            afterRestart.isAuthorized(token) shouldBe true
        }

    @Test
    fun `a read error while pairing a new phone does not lock out the phones already paired`() =
        runTest {
            pairing.startPairing()
            val first = pairing.pair("482913", "x").getOrNull()!!
            val afterRestart = PairDeviceService(storage, clock, secrets)
            storage.failReads = 1
            secrets.token = "e".repeat(64)
            afterRestart.startPairing()
            val second = afterRestart.pair("482913", "y").getOrNull()!!
            afterRestart.isAuthorized(first) // may hit the pending read error: transient refusal is fine
            storage.failReads shouldBe 0
            afterRestart.isAuthorized(first) shouldBe true
            afterRestart.isAuthorized(second) shouldBe true
        }

    @Test
    fun `a storage write failure does not hand out a token`() =
        runTest {
            storage.failWrites = true
            pairing.startPairing()
            pairing.pair("482913", "x").errorOrNull() shouldBe DomainError.StorageUnavailable
        }

    @Test
    fun `secure generator gives 6 digits and 256-bit hex tokens`() {
        val generator = SecureSecretGenerator()
        generator.pin(6) shouldMatch Regex("\\d{6}")
        generator.token(32) shouldMatch Regex("[0-9a-f]{64}")
        generator.token(32) shouldNotBe generator.token(32)
    }
}
