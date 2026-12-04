package dev.vizyovoice.eval

import dev.vizyovoice.domain.port.outbound.Interpretation
import java.util.Locale

/** Renders the evaluation as Markdown (French, like the other project documents). */
object ReportWriter {
    private const val PERCENT = 100

    fun render(
        reports: List<InterpreterReport>,
        caseCount: Int,
    ): String =
        buildString {
            appendLine("# Rapport d'évaluation des interpréteurs")
            appendLine()
            appendLine("Généré par `./gradlew :eval:run` à partir de `eval/utterances.csv` ($caseCount phrases).")
            appendLine(
                "Contexte : toutes les applis installées, macros « mode film » et « je vais dormir ». " +
                    "Une phrase est réussie si la liste de commandes obtenue est identique à l'attendue (ordre compris) ; " +
                    "pour une phrase hors sujet, si l'interpréteur ne comprend pas ou ne renvoie aucune commande.",
            )
            appendLine()
            appendSummary(reports)
            reports.forEach { appendFailures(it) }
        }.trimEnd() + "\n"

    private fun StringBuilder.appendSummary(reports: List<InterpreterReport>) {
        appendLine("## Récapitulatif")
        appendLine()
        appendLine("| Interpréteur | Précision | Réussites | Latence moyenne | Latence p95 |")
        appendLine("|---|---:|---:|---:|---:|")
        reports.forEach {
            val accuracy = format("%.1f %%", it.accuracy * PERCENT)
            val mean = format("%.3f ms", it.meanLatencyMillis)
            val p95 = format("%.3f ms", it.p95LatencyMillis)
            appendLine("| ${cell(it.name)} | $accuracy | ${it.successes}/${it.results.size} | $mean | $p95 |")
        }
        appendLine()
    }

    private fun StringBuilder.appendFailures(report: InterpreterReport) {
        appendLine("## Échecs — ${report.name}")
        appendLine()
        if (report.failures.isEmpty()) {
            appendLine("Aucun échec.")
            appendLine()
            return
        }
        appendLine("| Phrase | Attendu | Obtenu |")
        appendLine("|---|---|---|")
        report.failures.forEach {
            appendLine(
                "| ${cell(it.case.utterance)} | ${cell(CommandCodec.formatList(it.case.expected))} | ${cell(describe(it.obtained))} |",
            )
        }
        appendLine()
    }

    fun describe(interpretation: Interpretation): String =
        when (interpretation) {
            is Interpretation.Understood -> CommandCodec.formatList(interpretation.commands)
            is Interpretation.NotUnderstood -> "non compris"
            is Interpretation.Unavailable -> "indisponible (${interpretation.reason})"
        }

    /** Escapes the Markdown table separator, which also separates commands in a list. */
    private fun cell(text: String): String = text.replace("|", "\\|")

    private fun format(
        pattern: String,
        value: Double,
    ): String = String.format(Locale.FRANCE, pattern, value)
}
