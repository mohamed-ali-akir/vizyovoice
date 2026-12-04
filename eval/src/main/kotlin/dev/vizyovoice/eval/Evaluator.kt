package dev.vizyovoice.eval

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.port.outbound.InterpreterPort

/** Runs every case through an interpreter and times each call. */
class Evaluator(
    private val available: AvailableActions,
    private val clock: () -> Long = System::nanoTime,
) {
    suspend fun evaluate(
        name: String,
        interpreter: InterpreterPort,
        cases: List<EvalCase>,
        warmUp: Boolean = true,
    ): InterpreterReport {
        // One untimed pass first, so that class loading and JIT do not weigh on the first measured cases.
        if (warmUp) cases.forEach { interpreter.interpret(it.utterance, available) }
        val results =
            cases.map { case ->
                val start = clock()
                val obtained = interpreter.interpret(case.utterance, available)
                CaseResult(case, obtained, latencyMillis = (clock() - start) / NANOS_PER_MILLI)
            }
        return InterpreterReport(name, results)
    }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000.0
    }
}
