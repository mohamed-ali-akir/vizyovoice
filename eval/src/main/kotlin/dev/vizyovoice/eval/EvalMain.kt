package dev.vizyovoice.eval

import dev.vizyovoice.adapters.ollama.OllamaConfig
import dev.vizyovoice.adapters.ollama.OllamaInterpreter
import dev.vizyovoice.adapters.rules.RulesInterpreter
import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.port.outbound.InterpreterPort
import dev.vizyovoice.domain.service.CommandValidator
import dev.vizyovoice.domain.service.ExactFirstInterpreter
import dev.vizyovoice.domain.service.FallbackInterpreter
import kotlinx.coroutines.runBlocking
import java.io.File

/** Context shared by every case: all apps installed, the two macros used in the set. */
val EVAL_CONTEXT = AvailableActions(installedApps = KnownApp.entries.toSet(), macroNames = setOf("mode film", "je vais dormir"))

/**
 * Interpreters compared by the report, in display order. Ollama entries are added only for models that answer
 * (the report still builds when the PC is off). Set `OLLAMA_URL` and `EVAL_MODELS` (comma-separated) to override.
 */
suspend fun interpreters(): List<Pair<String, InterpreterPort>> {
    val rules = RulesInterpreter()
    val url = System.getenv("OLLAMA_URL") ?: "http://localhost:11434"
    val models = (System.getenv("EVAL_MODELS") ?: "qwen2.5:3b,qwen3.5:4b").split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val ollama =
        models.flatMap { model ->
            val llm = OllamaInterpreter.create { OllamaConfig(url, model) }
            // Load the model first: the 2.5 s budget applies to warm calls, as on the projector.
            if (llm.warmUp()) {
                listOf(
                    "Ollama $model seul" to llm,
                    "Ollama $model puis règles" to FallbackInterpreter(llm, rules),
                    // What the projector runs: fixed phrasings first, the LLM for the rest.
                    "Règles exactes, puis Ollama $model" to
                        ExactFirstInterpreter(rules, FallbackInterpreter(llm, rules), CommandValidator()),
                )
            } else {
                println("Skipping $model: not reachable at $url")
                emptyList()
            }
        }
    return listOf("Règles (hors ligne)" to rules) + ollama
}

/** Usage: `./gradlew :eval:run [--args="<utterances.csv> <REPORT.md>"]`, paths relative to the repository root. */
fun main(args: Array<String>): Unit =
    runBlocking {
        val input = File(args.getOrElse(0) { "eval/utterances.csv" })
        val output = File(args.getOrElse(1) { "eval/REPORT.md" })
        val cases = UtteranceCsv.parse(input.readLines(Charsets.UTF_8))
        val evaluator = Evaluator(EVAL_CONTEXT)
        val reports = interpreters().map { (name, interpreter) -> evaluator.evaluate(name, interpreter, cases) }
        output.writeText(ReportWriter.render(reports, cases.size), Charsets.UTF_8)
        reports.forEach { println("${it.name}: ${it.successes}/${it.results.size} (${output.path})") }
    }
