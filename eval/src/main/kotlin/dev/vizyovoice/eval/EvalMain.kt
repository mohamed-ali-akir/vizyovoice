package dev.vizyovoice.eval

import dev.vizyovoice.adapters.rules.RulesInterpreter
import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.port.outbound.InterpreterPort
import kotlinx.coroutines.runBlocking
import java.io.File

/** Context shared by every case: all apps installed, the two macros used in the set. */
val EVAL_CONTEXT = AvailableActions(installedApps = KnownApp.entries.toSet(), macroNames = setOf("mode film", "je vais dormir"))

/** Interpreters compared by the report, in display order. */
fun interpreters(): List<Pair<String, InterpreterPort>> =
    listOf(
        "Règles (hors ligne)" to RulesInterpreter(),
        // J7: add the Ollama interpreter(s) here, one entry per model compared
        // (e.g. "Ollama qwen2.5:3b" to OllamaInterpreter(...)), behind a reachability check so the report
        // still builds when the PC is off.
    )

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
