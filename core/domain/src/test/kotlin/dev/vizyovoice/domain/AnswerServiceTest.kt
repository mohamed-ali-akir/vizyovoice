package dev.vizyovoice.domain

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.port.outbound.AnswerPort
import dev.vizyovoice.domain.port.outbound.Interpretation
import dev.vizyovoice.domain.service.AnswerService
import dev.vizyovoice.domain.service.AssistantActions
import dev.vizyovoice.domain.service.AvailableActionsProvider
import dev.vizyovoice.domain.service.CommandExecutor
import dev.vizyovoice.domain.service.CommandPipeline
import dev.vizyovoice.domain.service.CommandValidator
import dev.vizyovoice.domain.service.FeedbackHub
import dev.vizyovoice.domain.service.HandleUtteranceService
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldEndWith
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class AnswerServiceTest {
    private val clock = FakeClock()
    private val asked = mutableListOf<String>()
    private var reply: String? = "Le ciel est bleu car l'air diffuse surtout la lumière bleue du soleil."
    private val service =
        AnswerService(
            AnswerPort { question ->
                asked += question
                reply
            },
            clock,
        )

    private suspend fun ask(question: String) = service.run(Command.Ask(question))

    @Test
    fun `a general question gets the model's short answer`(): Unit =
        runBlocking {
            ask("pourquoi le ciel est bleu ?") shouldBe
                Outcome.Success("Le ciel est bleu car l'air diffuse surtout la lumière bleue du soleil.")
            asked shouldBe listOf("pourquoi le ciel est bleu ?")
            service.run(Command.Announce("x")) shouldBe null
        }

    @Test
    fun `news, prices, scores, religious rulings and health are not asked to the model`(): Unit =
        runBlocking {
            listOf(
                "c'est quoi les infos aujourd'hui ?",
                "combien coûte un iPhone ?",
                "qui a gagné le match hier ?",
                "qui est le président de la France ?",
                "est-ce que les crevettes c'est halal ?",
                "quel médicament pour la fièvre ?",
            ).forEach { (ask(it) as Outcome.Success).value.startsWith("Je ne sais pas") shouldBe false }
            asked shouldBe emptyList()
            (ask("est-ce que c'est haram de jouer aux cartes ?") as Outcome.Success).value shouldEndWith "à l'imam de la mosquée."
            listOf("combien vaut un dollar ?", "quel est le dernier iPhone ?", "qui est champion du monde ?", "quel jour tombe l'Aïd ?")
                .forEach { ask(it) }
            asked shouldBe emptyList()
            // History, fruit and science go to the model.
            listOf(
                "qui était le premier roi de France ?",
                "qui a gagné la bataille de Waterloo ?",
                "c'est quoi une pêche ?",
                "quel âge a la Terre ?",
            ).forEach { ask(it) }
            asked.size shouldBe 4
        }

    @Test
    fun `the time and the date come from the clock`(): Unit =
        runBlocking {
            clock.now =
                java.time.LocalDateTime
                    .parse("2026-12-05T14:07")
                    .atZone(java.time.ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            ask("quelle heure est-il ?") shouldBe Outcome.Success("Il est 14 h 07.")
            ask("on est quel jour ?") shouldBe Outcome.Success("Nous sommes le samedi 5 décembre 2026.")
            // Not the time here and now: refused, never the local clock.
            (ask("quelle heure est-il à Tokyo ?") as Outcome.Success).value.startsWith("Il est") shouldBe false
            asked shouldBe emptyList()
        }

    @Test
    fun `an unknown answer, a long answer and an offline model`(): Unit =
        runBlocking {
            reply = AnswerPort.UNKNOWN
            ask("qui a inventé le couscous ?") shouldBe Outcome.Success("Je ne sais pas répondre à cette question.")
            reply = "Première phrase assez longue pour compter. ".repeat(12)
            val long = (ask("raconte-moi une histoire") as Outcome.Success).value
            (long.length <= 320) shouldBe true
            long shouldEndWith "."
            reply = null
            ask("c'est quoi un volcan ?") shouldBe Outcome.Failure(DomainError.AssistantUnavailable)
        }

    @Test
    fun `a sentence nobody understood becomes a question only when it is one`(): Unit =
        runBlocking {
            val log = DeviceLog()
            val launcher = FakeLauncher(log = log)
            val storage = InMemoryStorage()
            val validator = CommandValidator()
            val executor =
                CommandExecutor(
                    FakeVolume(current = 50, log = log),
                    launcher,
                    FakeMedia(log),
                    FakeTimer(log),
                    storage,
                    validator,
                    FakeVideoFinder(),
                    assistant = AssistantActions.of(service),
                )
            val speech = FakeSpeech()
            val pipeline = CommandPipeline(storage, validator, executor, FeedbackHub(FakeOverlay(), speech), prefetch = service)
            val handle =
                HandleUtteranceService(
                    FakeInterpreter(Interpretation.NotUnderstood()),
                    AvailableActionsProvider(launcher, storage),
                    pipeline,
                )

            handle("c'est quoi un volcan").message shouldBe "Le ciel est bleu car l'air diffuse surtout la lumière bleue du soleil."
            // Fetched once, before the executor's lock.
            asked shouldBe listOf("c'est quoi un volcan")
            handle("banane violette").message shouldBe DomainError.NotUnderstood.message

            // The answer is said aloud.
            speech.said shouldBe listOf("Le ciel est bleu car l'air diffuse surtout la lumière bleue du soleil.")
        }
}
