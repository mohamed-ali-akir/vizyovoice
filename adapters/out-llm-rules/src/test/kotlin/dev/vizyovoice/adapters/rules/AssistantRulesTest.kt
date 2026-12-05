package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.InfoTopic
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.Prayer
import dev.vizyovoice.domain.port.outbound.Interpretation
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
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

    @ParameterizedTest(name = "{0}")
    @CsvSource(
        delimiter = '|',
        value = [
            "C'est quand le Maghrib ?|PRAYER_TIME|MAGHRIB",
            "à quelle heure est le maghreb|PRAYER_TIME|MAGHRIB",
            "il reste combien avant l'Asr|PRAYER_TIME|ASR",
            "l'heure du Fajr|PRAYER_TIME|FAJR",
            "le sobh c'est à quelle heure|PRAYER_TIME|FAJR",
            "Dohr ?|PRAYER_TIME|DHUHR",
            "c'est quand Icha|PRAYER_TIME|ISHA",
            "c'est quand Aïcha|PRAYER_TIME|ISHA",
            "quelle est la prochaine prière|NEXT_PRAYER|",
            "c'est quand la prière|NEXT_PRAYER|",
            "les horaires de prière|PRAYER_TIMES|",
            "donne-moi les heures de prière|PRAYER_TIMES|",
            "les prières d'aujourd'hui|PRAYER_TIMES|",
            "on est quel jour dans le calendrier musulman|HIJRI_DATE|",
            "c'est quoi la date hégirienne|HIJRI_DATE|",
            "quel temps fait-il|WEATHER|",
            "c'est quoi la météo aujourd'hui|WEATHER|",
            "quelle température fait-il dehors|WEATHER|",
            "il va pleuvoir demain ?|WEATHER_TOMORROW|",
            "quel temps fera-t-il demain|WEATHER_TOMORROW|",
            "c'est quand l'iftar|IFTAR|",
            "à quelle heure on mange le ftour|IFTAR|",
            "c'est quand la fin du suhour|SUHOOR|",
            "le ramadan commence quand|RAMADAN|",
            "combien de jours avant le Ramadan|RAMADAN|",
            "à quelle heure est la prière|NEXT_PRAYER|",
            "la prière c'est à quelle heure|NEXT_PRAYER|",
            "le Maghrib|PRAYER_TIME|MAGHRIB",
        ],
    )
    fun `answers prayer, Hijri and Ramadan questions from data`(
        text: String,
        topic: InfoTopic,
        prayer: Prayer?,
    ) {
        commandsOf(text) shouldBe listOf(Command.Tell(topic, prayer))
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["cherche ramadan sur youtube", "lance la dernière vidéo de Maghreb United"])
    fun `a search or a video about these words stays a search or a video`(text: String) {
        commandsOf(text).none { it is Command.Tell } shouldBe true
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(
        strings = [
            "Aïcha est partie au marché",
            "le dohr de ma grand-mère est joli",
            "affiche bon ramadan à papa",
            "joyeux ramadan",
            "dis bon ftour à tout le monde",
            "le sob",
            "thor",
            "Aïcha",
        ],
    )
    fun `a prayer name in an unrelated sentence is not a question`(text: String) {
        val result = interpret(text)
        if (result is Interpretation.Understood) result.commands.none { it is Command.Tell } shouldBe true
    }
}
