package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.port.outbound.Interpretation
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/** Phrasings of the assistant features added in wave 2 (security, prayer times...). */
class AssistantRulesTest {
    private val interpreter = RulesInterpreter()
    private val available = AvailableActions(KnownApp.entries.toSet(), emptySet())

    private fun interpret(text: String): Interpretation = runBlocking { interpreter.interpret(text, available) }

    private fun commandsOf(text: String): List<Command> = interpret(text).shouldBeInstanceOf<Interpretation.Understood>().commands

    @ParameterizedTest(name = "{0}")
    @ValueSource(
        strings = [
            "coupe le débogage", "Désactive l'ADB", "ferme le débogage USB", "arrête le mode débogage",
            "coupe l'adb s'il te plaît",
        ],
    )
    fun `closes network ADB`(text: String) {
        commandsOf(text) shouldBe listOf(Command.DisableDebugging)
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["active le débogage", "allume l'adb", "lance le débogage"])
    fun `never turns ADB back on by voice`(text: String) {
        val result = interpret(text)
        if (result is Interpretation.Understood) {
            result.commands.none { it is Command.DisableDebugging || it is Command.OpenDebugging } shouldBe true
        }
    }
}
