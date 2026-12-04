package dev.vizyovoice.eval

import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.CommandPlan
import dev.vizyovoice.domain.port.outbound.Interpretation
import kotlin.math.ceil

/** Outcome of one case for one interpreter. */
data class CaseResult(
    val case: EvalCase,
    val obtained: Interpretation,
    val latencyMillis: Double,
) {
    val correct: Boolean get() = Scoring.isCorrect(case.expected, obtained)
}

/** Scores of one interpreter over the whole set. */
data class InterpreterReport(
    val name: String,
    val results: List<CaseResult>,
) {
    val successes: Int get() = results.count(CaseResult::correct)
    val accuracy: Double get() = Scoring.accuracy(results)
    val meanLatencyMillis: Double get() = Scoring.mean(results.map(CaseResult::latencyMillis))
    val p95LatencyMillis: Double get() = Scoring.percentile95(results.map(CaseResult::latencyMillis))
    val failures: List<CaseResult> get() = results.filterNot(CaseResult::correct)
}

object Scoring {
    private const val P95 = 0.95

    /**
     * Exact match on what would execute: same commands in the same order, after the domain drops redundant app
     * launches ([CommandPlan.withoutRedundantLaunches]). For an off-topic case (nothing expected), refusing
     * ([Interpretation.NotUnderstood]) and answering an empty list both count as correct. [Interpretation.Unavailable] never does.
     */
    fun isCorrect(
        expected: List<Command>,
        obtained: Interpretation,
    ): Boolean =
        when (obtained) {
            is Interpretation.Understood -> plan(obtained.commands) == plan(expected)
            is Interpretation.NotUnderstood -> expected.isEmpty()
            is Interpretation.Unavailable -> false
        }

    private fun plan(commands: List<Command>) = CommandPlan.withoutRedundantLaunches(commands)

    /** Share of correct cases, 0.0..1.0 (0.0 for no case). */
    fun accuracy(results: List<CaseResult>): Double {
        if (results.isEmpty()) return 0.0
        return results.count(CaseResult::correct).toDouble() / results.size
    }

    fun mean(values: List<Double>): Double = if (values.isEmpty()) 0.0 else values.average()

    /** Nearest-rank 95th percentile. */
    fun percentile95(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val rank = ceil(P95 * sorted.size).toInt().coerceIn(1, sorted.size)
        return sorted[rank - 1]
    }
}
