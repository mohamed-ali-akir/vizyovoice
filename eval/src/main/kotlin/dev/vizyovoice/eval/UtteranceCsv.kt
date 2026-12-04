package dev.vizyovoice.eval

import dev.vizyovoice.domain.model.Command

/** One evaluation case: what the user says and the exact commands expected (empty = off-topic, nothing to do). */
data class EvalCase(
    val utterance: String,
    val expected: List<Command>,
)

/** Reads `utterances.csv`: header `utterance;expected`, one case per line, blank lines and `#` comments ignored. */
object UtteranceCsv {
    const val HEADER = "utterance;expected"
    private const val SEPARATOR = ';'

    fun parse(lines: List<String>): List<EvalCase> {
        require(lines.firstOrNull()?.trim() == HEADER) { "The first line must be '$HEADER'" }
        return lines
            .withIndex()
            .drop(1)
            .filterNot { (_, line) -> line.isBlank() || line.trimStart().startsWith("#") }
            .map { (index, line) -> parseLine(line, lineNumber = index + 1) }
    }

    private fun parseLine(
        line: String,
        lineNumber: Int,
    ): EvalCase {
        val fields = line.split(SEPARATOR)
        require(fields.size == 2) { "Line $lineNumber: expected 2 fields separated by '$SEPARATOR', got ${fields.size}" }
        val (utterance, expected) = fields.map(String::trim)
        require(utterance.isNotEmpty()) { "Line $lineNumber: empty utterance" }
        val commands =
            runCatching { CommandCodec.parseList(expected) }
                .getOrElse { throw IllegalArgumentException("Line $lineNumber: ${it.message}", it) }
        return EvalCase(utterance, commands)
    }
}
