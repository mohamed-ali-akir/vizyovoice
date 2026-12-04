package dev.vizyovoice.domain

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.port.outbound.Interpretation
import dev.vizyovoice.domain.service.CommandValidator
import dev.vizyovoice.domain.service.ExactFirstInterpreter
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class ExactFirstInterpreterTest {
    private val available = AvailableActions(setOf(KnownApp.YOUTUBE), setOf("mode film"))
    private val exact = FakeInterpreter(Interpretation.NotUnderstood())
    private val general = FakeInterpreter(Interpretation.Understood(listOf(Command.AdjustVolume(20))))
    private val chain = ExactFirstInterpreter(exact, general, CommandValidator())

    @Test
    fun `a fully understood fixed phrasing wins over the LLM`(): Unit =
        runTest {
            exact.answer = Interpretation.Understood(listOf(Command.SetVolume(70)), offline = true)

            chain.interpret("monte le son à 70", available) shouldBe
                Interpretation.Understood(listOf(Command.SetVolume(70)), offline = false)
            general.calls shouldBe 0
        }

    @Test
    fun `anything else goes to the general interpreter`(): Unit =
        runTest {
            chain.interpret("c'est trop fort", available) shouldBe Interpretation.Understood(listOf(Command.AdjustVolume(20)))

            exact.answer = Interpretation.Understood(emptyList())
            chain.interpret("…", available) shouldBe Interpretation.Understood(listOf(Command.AdjustVolume(20)))
            general.calls shouldBe 2
        }

    @Test
    fun `an invalid exact answer lets the LLM try, an unknown macro for instance`(): Unit =
        runTest {
            exact.answer = Interpretation.Understood(listOf(Command.RunMacro("cinéma")))

            chain.interpret("mode cinéma", available) shouldBe Interpretation.Understood(listOf(Command.AdjustVolume(20)))
        }
}
