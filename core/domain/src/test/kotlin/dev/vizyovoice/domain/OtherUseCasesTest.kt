package dev.vizyovoice.domain

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.error.errorOrNull
import dev.vizyovoice.domain.error.flatMap
import dev.vizyovoice.domain.error.getOrNull
import dev.vizyovoice.domain.error.map
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.port.outbound.Interpretation
import dev.vizyovoice.domain.port.outbound.VolumePort
import dev.vizyovoice.domain.service.AvailableActionsProvider
import dev.vizyovoice.domain.service.CommandValidator
import dev.vizyovoice.domain.service.FallbackInterpreter
import dev.vizyovoice.domain.service.GetStatusService
import dev.vizyovoice.domain.service.ManageMacrosService
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class FallbackInterpreterTest {
    private val pause = Interpretation.Understood(listOf(Command.Media(MediaAction.PAUSE)))
    private val primary = FakeInterpreter(pause)
    private val rules = FakeInterpreter(Interpretation.Understood(listOf(Command.Media(MediaAction.PLAY))))
    private val chain = FallbackInterpreter(primary, rules)

    @Test
    fun `primary answer wins when understood`() =
        runTest {
            chain.interpret("pause", allApps) shouldBe pause
            rules.calls shouldBe 0
        }

    @Test
    fun `unavailable primary falls back to rules, flagged offline`() =
        runTest {
            primary.answer = Interpretation.Unavailable("timeout")
            chain.interpret("lecture", allApps) shouldBe
                Interpretation.Understood(listOf(Command.Media(MediaAction.PLAY)), offline = true)
        }

    @Test
    fun `unavailable primary and rules not understanding gives not understood`() =
        runTest {
            primary.answer = Interpretation.Unavailable("timeout")
            rules.answer = Interpretation.NotUnderstood()
            chain.interpret("blabla", allApps) shouldBe Interpretation.NotUnderstood(offline = true)
        }

    @Test
    fun `off-topic for the primary still gets a chance with the rules, not offline`() =
        runTest {
            primary.answer = Interpretation.NotUnderstood()
            chain.interpret("lecture", allApps) shouldBe Interpretation.Understood(listOf(Command.Media(MediaAction.PLAY)))
        }

    @Test
    fun `primary understood with no command gets a second opinion`() =
        runTest {
            primary.answer = Interpretation.Understood(emptyList())
            chain.interpret("lecture", allApps) shouldBe Interpretation.Understood(listOf(Command.Media(MediaAction.PLAY)))
        }

    @Test
    fun `a crashing fallback is unavailable`() =
        runTest {
            primary.answer = Interpretation.Unavailable("timeout")
            val crashing =
                object : dev.vizyovoice.domain.port.outbound.InterpreterPort {
                    override suspend fun interpret(
                        text: String,
                        available: dev.vizyovoice.domain.model.AvailableActions,
                    ): Interpretation = error("regex bug")
                }
            (FallbackInterpreter(primary, crashing).interpret("x", allApps) is Interpretation.Unavailable) shouldBe true
        }

    @Test
    fun `a crashing primary is treated as unavailable`() =
        runTest {
            val crashing =
                object : dev.vizyovoice.domain.port.outbound.InterpreterPort {
                    override suspend fun interpret(
                        text: String,
                        available: dev.vizyovoice.domain.model.AvailableActions,
                    ): Interpretation = error("network down")

                    override suspend fun isOnline(): Boolean = error("network down")
                }
            val chain = FallbackInterpreter(crashing, rules)
            (chain.interpret("lecture", allApps) as Interpretation.Understood).offline shouldBe true
            chain.isOnline() shouldBe false
        }

    @Test
    fun `online status comes from the primary`() =
        runTest {
            primary.online = false
            chain.isOnline() shouldBe false
        }
}

class ManageMacrosTest {
    private val storage = InMemoryStorage()
    private val launcher = FakeLauncher(installed = setOf(KnownApp.YOUTUBE))
    private val macros = ManageMacrosService(storage, AvailableActionsProvider(launcher, storage), CommandValidator())

    @Test
    fun `save stores a normalized macro and list is sorted`() =
        runTest {
            macros.save(Macro("Zen", listOf(Command.SetVolume(10)))).getOrNull()?.name shouldBe "zen"
            macros.save(Macro(" Mode  Film", listOf(Command.LaunchApp(KnownApp.YOUTUBE))))
            macros.list().map { it.name } shouldContainExactly listOf("mode film", "zen")
        }

    @Test
    fun `invalid macros are not stored`() =
        runTest {
            macros.save(Macro("netflix", listOf(Command.LaunchApp(KnownApp.NETFLIX)))).errorOrNull() shouldBe
                DomainError.AppNotInstalled(KnownApp.NETFLIX)
            storage.macroMap.size shouldBe 0
        }

    @Test
    fun `storage write failure is a business error`() =
        runTest {
            storage.failWrites = true
            macros.save(Macro("zen", listOf(Command.SetVolume(10)))).errorOrNull() shouldBe DomainError.StorageUnavailable
        }

    @Test
    fun `delete by any spelling of the name, unknown name is an error`() =
        runTest {
            macros.save(Macro("mode film", listOf(Command.SetVolume(10))))
            macros.delete("MODE FILM") shouldBe Outcome.Success(Unit)
            macros.delete("mode film").errorOrNull() shouldBe DomainError.UnknownMacro("mode film")
        }
}

class GetStatusTest {
    @Test
    fun `status reports version, volume, apps and AI state`() =
        runTest {
            val storage = InMemoryStorage()
            val status =
                GetStatusService(
                    version = "0.1.0",
                    volume = FakeVolume(current = 42),
                    available = AvailableActionsProvider(FakeLauncher(installed = setOf(KnownApp.KODI)), storage),
                    interpreter = FakeInterpreter(Interpretation.NotUnderstood(), online = false),
                )()
            status.version shouldBe "0.1.0"
            status.volume shouldBe 42
            status.installedApps shouldBe setOf(KnownApp.KODI)
            status.aiOnline shouldBe false
        }

    @Test
    fun `a failing volume read gives -1`() =
        runTest {
            val broken =
                object : VolumePort {
                    override suspend fun level(): Int = error("no audio")

                    override suspend fun setLevel(level: Int): Boolean = false
                }
            val storage = InMemoryStorage()
            GetStatusService(
                "1",
                broken,
                AvailableActionsProvider(FakeLauncher(), storage),
                FakeInterpreter(Interpretation.NotUnderstood()),
            )()
                .volume shouldBe -1
        }
}

class OutcomeTest {
    @Test
    fun `map and flatMap only touch successes`() {
        val ok: Outcome<Int> = Outcome.Success(2)
        val ko: Outcome<Int> = Outcome.Failure(DomainError.InvalidPin)
        ok.map { it * 2 }.getOrNull() shouldBe 4
        ko.map { it * 2 }.errorOrNull() shouldBe DomainError.InvalidPin
        ok.flatMap { Outcome.Failure(DomainError.PinExpired) }.errorOrNull() shouldBe DomainError.PinExpired
        ko.flatMap { Outcome.Success(it) }.getOrNull().shouldBeNull()
    }
}
