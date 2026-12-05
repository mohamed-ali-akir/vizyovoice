package dev.vizyovoice.adapters.rules

import java.text.Normalizer

/**
 * A word of the utterance.
 *
 * @property key folded form used for matching: lowercase, without accents.
 * @property start index of the first character in the (NFC-normalized) source text.
 * @property end index after the last character in the source text.
 */
internal data class Token(
    val key: String,
    val start: Int,
    val end: Int,
)

/** Splits text into segments (separated by hard punctuation) of folded word tokens. */
internal object Tokenizer {
    /**
     * A run of letters, a run of digits ("1h30" gives 1, h, 30), or a clause-breaking punctuation mark.
     * A dot before a web suffix ("france.tv") is part of a name, not the end of a sentence; any other dot is.
     */
    private val PIECE = Regex("""(\p{L}+|\p{N}+)|([,;!?]|\.(?!(?:tv|fr|com)\b))""", RegexOption.IGNORE_CASE)

    /** [text] must already be NFC-normalized so that token offsets point into it. */
    fun segments(text: String): List<List<Token>> {
        val folded = fold(text)
        val segments = mutableListOf(mutableListOf<Token>())
        PIECE.findAll(folded).forEach { piece ->
            val word = piece.groups[1]
            if (word == null) {
                segments += mutableListOf<Token>()
            } else {
                segments.last() += Token(word.value, word.range.first, word.range.last + 1)
            }
        }
        return segments.filter { it.isNotEmpty() }
    }

    /** Space-separated folded words of [text], used to compare free names such as macro names. */
    fun keysOf(text: String): String = segments(nfc(text)).flatten().joinToString(" ") { it.key }

    fun nfc(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)

    /** Lowercases and strips accents character by character, so offsets stay aligned with the source. */
    private fun fold(text: String): String =
        buildString(text.length) {
            text.forEach { char -> append(foldChar(char)) }
        }

    private fun foldChar(char: Char): Char {
        val base = Normalizer.normalize(char.toString(), Normalizer.Form.NFD).first()
        return if (Character.getType(base) == Character.NON_SPACING_MARK.toInt()) ' ' else base.lowercaseChar()
    }
}
