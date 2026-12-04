package dev.vizyovoice.eval

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.port.outbound.Interpretation
import dev.vizyovoice.domain.port.outbound.InterpreterPort
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class ScoringTest {
    private val pause = Command.Media(MediaAction.PAUSE)
    private val play = Command.Media(MediaAction.PLAY)

    @Test
    fun `requires the exact same commands in the same order`() {
        Scoring.isCorrect(listOf(pause, play), Interpretation.Understood(listOf(pause, play))) shouldBe true
        Scoring.isCorrect(listOf(pause, play), Interpretation.Understood(listOf(play, pause))) shouldBe false
        Scoring.isCorrect(listOf(pause, play), Interpretation.Understood(listOf(pause))) shouldBe false
        Scoring.isCorrect(listOf(pause), Interpretation.NotUnderstood()) shouldBe false
        Scoring.isCorrect(listOf(pause), Interpretation.Unavailable("timeout")) shouldBe false
    }

    @Test
    fun `compares what would execute, without redundant app launches`() {
        val launch = Command.LaunchApp(KnownApp.YOUTUBE)
        val search = Command.Search(KnownApp.YOUTUBE, "chats")
        Scoring.isCorrect(listOf(search), Interpretation.Understood(listOf(launch, search))) shouldBe true
        Scoring.isCorrect(listOf(launch, search), Interpretation.Understood(listOf(search))) shouldBe true
        Scoring.isCorrect(listOf(launch), Interpretation.Understood(listOf(search))) shouldBe false
    }

    @Test
    fun `off-topic cases succeed when nothing is done`() {
        Scoring.isCorrect(emptyList(), Interpretation.NotUnderstood()) shouldBe true
        Scoring.isCorrect(emptyList(), Interpretation.Understood(emptyList())) shouldBe true
        Scoring.isCorrect(emptyList(), Interpretation.Understood(listOf(pause))) shouldBe false
        Scoring.isCorrect(emptyList(), Interpretation.Unavailable("down")) shouldBe false
    }

    @Test
    fun `computes accuracy, mean and nearest-rank p95`() {
        val ok = CaseResult(EvalCase("pause", listOf(pause)), Interpretation.Understood(listOf(pause)), 1.0)
        val ko = CaseResult(EvalCase("pause", listOf(pause)), Interpretation.NotUnderstood(), 3.0)
        Scoring.accuracy(listOf(ok, ok, ok, ko)) shouldBe (0.75 plusOrMinus 1e-9)
        Scoring.accuracy(emptyList()) shouldBe 0.0
        Scoring.mean(listOf(1.0, 2.0, 6.0)) shouldBe (3.0 plusOrMinus 1e-9)
        Scoring.mean(emptyList()) shouldBe 0.0
        Scoring.percentile95((1..100).map(Int::toDouble)) shouldBe 95.0
        Scoring.percentile95((1..10).map(Int::toDouble)) shouldBe 10.0
        Scoring.percentile95(listOf(4.0)) shouldBe 4.0
        Scoring.percentile95(emptyList()) shouldBe 0.0
    }

    @Test
    fun `evaluates an interpreter and renders its failures`() {
        val interpreter =
            object : InterpreterPort {
                override suspend fun interpret(
                    text: String,
                    available: AvailableActions,
                ): Interpretation = if (text == "pause") Interpretation.Understood(listOf(pause)) else Interpretation.NotUnderstood()
            }
        val cases =
            listOf(
                EvalCase("pause", listOf(pause)),
                EvalCase("reprends | vite", listOf(play, pause)),
                EvalCase("appelle maman", emptyList()),
            )
        var now = 0L
        val evaluator = Evaluator(EVAL_CONTEXT, clock = { now.also { now += 2_000_000 } })

        val report = runBlocking { evaluator.evaluate("Fake", interpreter, cases, warmUp = false) }

        report.successes shouldBe 2
        report.meanLatencyMillis shouldBe (2.0 plusOrMinus 1e-9)
        val markdown = ReportWriter.render(listOf(report), cases.size)
        markdown shouldContain "| Fake | 66,7 % | 2/3 | 2,000 ms | 2,000 ms |"
        markdown shouldContain "| reprends \\| vite | media:PLAY \\| media:PAUSE | non compris |"
        markdown shouldNotContain "appelle maman"
    }
}
