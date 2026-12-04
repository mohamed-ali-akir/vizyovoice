package dev.vizyovoice.domain

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.port.outbound.DebugBridgePort
import dev.vizyovoice.domain.port.outbound.Interpretation
import dev.vizyovoice.domain.service.AvailableActionsProvider
import dev.vizyovoice.domain.service.CommandExecutor
import dev.vizyovoice.domain.service.CommandPipeline
import dev.vizyovoice.domain.service.CommandValidator
import dev.vizyovoice.domain.service.DebugBridgeGuard
import dev.vizyovoice.domain.service.ExecuteCommandService
import dev.vizyovoice.domain.service.FeedbackHub
import dev.vizyovoice.domain.service.GuardEvent
import dev.vizyovoice.domain.service.HandleUtteranceService
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class FakeBridge(
    var open: Boolean = true,
    var allowed: Boolean = true,
    var crash: Boolean = false,
) : DebugBridgePort {
    var closes = 0

    override suspend fun isOpen(): Boolean {
        if (crash) error("settings unavailable")
        return open
    }

    override suspend fun canClose(): Boolean = allowed

    override suspend fun close(): Boolean {
        closes++
        if (allowed) open = false
        return allowed
    }

    override suspend fun open(): Boolean {
        if (allowed) open = true
        return allowed
    }
}

class DebugBridgeGuardTest {
    private val bridge = FakeBridge()
    private val overlay = FakeOverlay()
    private val clock = FakeClock(0)
    private var autoOff = 30
    private val guard = DebugBridgeGuard(bridge, overlay, clock) { autoOff }

    private fun minutes(n: Int) {
        clock.now = n * 60_000L
    }

    @Test
    fun `warns at once, stays quiet, then closes ADB after the delay`() =
        runTest {
            guard.check() shouldBe GuardEvent.OPEN_WARNED
            minutes(10)
            guard.check() shouldBe GuardEvent.OPEN_QUIET
            minutes(29)
            guard.check() shouldBe GuardEvent.OPEN_QUIET
            minutes(30)
            guard.check() shouldBe GuardEvent.CLOSED_AUTOMATICALLY
            guard.check() shouldBe GuardEvent.CLOSED

            bridge.open shouldBe false
            overlay.shown shouldContainExactly
                listOf(
                    "Débogage ADB ouvert à tout le Wi-Fi : coupure automatique dans 30 min",
                    "Débogage ADB coupé automatiquement (sécurité)",
                )
        }

    @Test
    fun `without the permission it only reminds, every 30 minutes`() =
        runTest {
            bridge.allowed = false

            guard.check() shouldBe GuardEvent.OPEN_WARNED
            minutes(29)
            guard.check() shouldBe GuardEvent.OPEN_QUIET
            minutes(30)
            guard.check() shouldBe GuardEvent.OPEN_WARNED
            minutes(90)
            guard.check() shouldBe GuardEvent.OPEN_WARNED

            bridge.closes shouldBe 0
            overlay.shown.first() shouldBe "Débogage ADB ouvert à tout le Wi-Fi : coupez-le dans les options pour les développeurs"
        }

    @Test
    fun `a delay of 0 never closes ADB`() =
        runTest {
            autoOff = 0
            guard.check()
            minutes(600)
            guard.check() shouldBe GuardEvent.OPEN_WARNED
            bridge.closes shouldBe 0
        }

    @Test
    fun `the delay restarts when ADB is opened again`() =
        runTest {
            guard.check()
            minutes(20)
            bridge.open = false
            guard.check() shouldBe GuardEvent.CLOSED
            minutes(25)
            bridge.open = true
            guard.check() shouldBe GuardEvent.OPEN_WARNED
            minutes(50)
            guard.check() shouldBe GuardEvent.OPEN_QUIET
            minutes(55)
            guard.check() shouldBe GuardEvent.CLOSED_AUTOMATICALLY
        }

    @Test
    fun `the remaining time is rounded up`() =
        runTest {
            bridge.open = false
            guard.check()
            clock.now = 90_000L
            bridge.open = true
            guard.check()
            minutes(31)
            guard.check()
            overlay.shown.first() shouldBe "Débogage ADB ouvert à tout le Wi-Fi : coupure automatique dans 30 min"
        }

    @Test
    fun `a settings failure keeps the countdown and never claims ADB is closed`() =
        runTest {
            guard.check() shouldBe GuardEvent.OPEN_WARNED
            minutes(20)
            bridge.crash = true
            guard.check() shouldBe GuardEvent.UNKNOWN
            guard.run(Command.DisableDebugging) shouldBe Outcome.Success("Débogage ADB coupé")
            bridge.closes shouldBe 1
        }

    @Test
    fun `the direct command opens a window through the whole pipeline, a sentence cannot`() =
        runTest {
            bridge.open = false
            val validator = CommandValidator()
            val storage = InMemoryStorage()
            val log = DeviceLog()
            val executor =
                CommandExecutor(
                    FakeVolume(50, log),
                    FakeLauncher(log = log),
                    FakeMedia(log),
                    FakeTimer(log),
                    storage,
                    validator,
                    FakeVideoFinder(),
                    guard,
                )
            val pipeline = CommandPipeline(storage, validator, executor, FeedbackHub(FakeOverlay()))
            val provider = AvailableActionsProvider(FakeLauncher(log = log), storage)

            val spoken =
                HandleUtteranceService(FakeInterpreter(Interpretation.Understood(listOf(Command.OpenDebugging(30)))), provider, pipeline)
            spoken("ouvre le débogage").error shouldBe DomainError.DirectCommandOnly
            bridge.open shouldBe false

            val direct = ExecuteCommandService(provider, pipeline)
            direct(Command.OpenDebugging(30)).message shouldBe "Débogage ADB ouvert pour 30 min (maintenance)"
            bridge.open shouldBe true
        }

    @Test
    fun `coupe le debogage closes ADB, or explains why it cannot`() =
        runTest {
            val executor =
                CommandExecutor(
                    FakeVolume(50, DeviceLog()),
                    FakeLauncher(log = DeviceLog()),
                    FakeMedia(DeviceLog()),
                    FakeTimer(DeviceLog()),
                    InMemoryStorage(),
                    CommandValidator(),
                    FakeVideoFinder(),
                    guard,
                )
            val available = AvailableActions(emptySet(), emptySet())

            bridge.allowed = false
            executor.execute(listOf(Command.DisableDebugging), available).failure shouldBe DomainError.DebugBridgeLocked
            bridge.allowed = true
            executor.execute(listOf(Command.DisableDebugging), available).phrases shouldContainExactly listOf("Débogage ADB coupé")
            executor.execute(listOf(Command.DisableDebugging), available).phrases shouldContainExactly
                listOf("Débogage ADB déjà coupé")
            guard.run(Command.Media(MediaAction.PLAY)) shouldBe null
        }

    @Test
    fun `a maintenance window reopens ADB and closes it after its own length, even with auto-off disabled`() =
        runTest {
            autoOff = 0
            bridge.open = false
            guard.run(Command.OpenDebugging(5)) shouldBe Outcome.Success("Débogage ADB ouvert pour 5 min (maintenance)")
            bridge.open shouldBe true
            minutes(4)
            guard.check() shouldBe GuardEvent.OPEN_WARNED
            minutes(5)
            guard.check() shouldBe GuardEvent.CLOSED_AUTOMATICALLY
            bridge.open shouldBe false
            overlay.shown.first() shouldBe "Débogage ADB ouvert à tout le Wi-Fi : coupure automatique dans 1 min"
        }

    @Test
    fun `a maintenance window needs the permission`() =
        runTest {
            bridge.allowed = false
            bridge.open = false
            guard.run(Command.OpenDebugging(5)) shouldBe Outcome.Failure(DomainError.DebugBridgeLocked)
            bridge.open shouldBe false
        }

    @Test
    fun `opening ADB is refused in spoken sentences and macros, and bounded`() {
        val validator = CommandValidator()
        val available = AvailableActions(emptySet(), emptySet())
        validator.validateUtterance(listOf(Command.OpenDebugging(30)), available) shouldBe
            Outcome.Failure(DomainError.DirectCommandOnly)
        validator.validateMacro(Macro("x", listOf(Command.OpenDebugging(30))), available) shouldBe
            Outcome.Failure(DomainError.DirectCommandOnly)
        validator.validate(Command.OpenDebugging(0), available) shouldBe Outcome.Failure(DomainError.DebugWindowOutOfRange(0))
        validator.validate(Command.OpenDebugging(121), available) shouldBe Outcome.Failure(DomainError.DebugWindowOutOfRange(121))
        validator.validate(Command.OpenDebugging(120), available) shouldBe Outcome.Success(Command.OpenDebugging(120))
    }

    @Test
    fun `without an assistant service the command fails cleanly`() =
        runTest {
            val executor =
                CommandExecutor(
                    FakeVolume(50, DeviceLog()),
                    FakeLauncher(log = DeviceLog()),
                    FakeMedia(DeviceLog()),
                    FakeTimer(DeviceLog()),
                    InMemoryStorage(),
                    CommandValidator(),
                    FakeVideoFinder(),
                )
            executor.execute(listOf(Command.DisableDebugging), AvailableActions(emptySet(), emptySet())).failure shouldBe
                DomainError.ExecutionFailed("coupure du débogage ADB")
        }
}
