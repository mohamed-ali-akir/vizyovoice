package dev.vizyovoice.adapters.rules

/**
 * One instruction of an utterance ("monte le son" in "monte le son et lance YouTube").
 *
 * @property keys folded words joined by single spaces, for regex matching.
 * @property numeric same as [keys] with number words turned into digits ("soixante dix" → "70").
 */
internal class Clause(
    private val source: String,
    private val tokens: List<Token>,
) {
    val keys: String = tokens.joinToString(" ") { it.key }
    val numeric: String = FrenchNumbers.toDigits(tokens.map(Token::key)).joinToString(" ")

    fun isEmpty(): Boolean = tokens.isEmpty()

    /** Original text (case, accents and inner punctuation kept) covered by a character [range] of [keys]. */
    fun original(range: IntRange): String {
        val first = tokens[tokenIndexAt(range.first)]
        val last = tokens[tokenIndexAt(range.last)]
        return source.substring(first.start, last.end)
    }

    private fun tokenIndexAt(offset: Int): Int = keys.substring(0, offset).count { it == ' ' }
}

/** Cuts an utterance into clauses on punctuation and on "et", "puis", "ensuite", then drops filler words. */
internal object ClauseSplitter {
    private val CONNECTORS = setOf("et", "puis", "ensuite")
    private val HALVES = setOf("demi", "demie", "quart")
    private val TIME_UNITS = setOf("heure", "heures", "h", "minute", "minutes", "min", "mn")

    fun split(text: String): List<Clause> {
        val source = Tokenizer.nfc(text)
        return Tokenizer
            .segments(source)
            .flatMap(::splitOnConnectors)
            .map { Clause(source, Fillers.strip(it)) }
            .filterNot(Clause::isEmpty)
    }

    /**
     * The whole utterance as one clause, connectors and punctuation kept: for a reminder whose own words contain
     * "et" or a comma ("rappelle-moi d'acheter du pain et du lait").
     */
    fun whole(text: String): Clause {
        val source = Tokenizer.nfc(text)
        return Clause(source, Fillers.strip(Tokenizer.segments(source).flatten()))
    }

    private fun splitOnConnectors(tokens: List<Token>): List<List<Token>> {
        val clauses = mutableListOf(mutableListOf<Token>())
        tokens.forEachIndexed { index, token ->
            if (isConnector(tokens, index)) clauses += mutableListOf<Token>() else clauses.last() += token
        }
        return clauses
    }

    private fun isConnector(
        tokens: List<Token>,
        index: Int,
    ): Boolean {
        val key = tokens[index].key
        if (key !in CONNECTORS) return false
        return key != "et" || !joinsQuantity(tokens.getOrNull(index - 1)?.key, tokens.getOrNull(index + 1)?.key)
    }

    /** "vingt et un", "une heure et demie", "2 minutes et 30 secondes": here "et" belongs to a quantity. */
    private fun joinsQuantity(
        previous: String?,
        next: String?,
    ): Boolean =
        (FrenchNumbers.isTens(previous) && FrenchNumbers.canFollowEt(next)) ||
            next in HALVES ||
            (previous in TIME_UNITS && FrenchNumbers.startsNumber(next))
}

/** Politeness and hesitation words that carry no instruction. */
internal object Fillers {
    /** Removed wherever they appear; longest first so "merci beaucoup" goes before "merci". */
    private val ANYWHERE =
        listOf(
            "s il te plait",
            "s il vous plait",
            "merci beaucoup",
            "merci",
            "stp",
            "svp",
            "ok",
            "okay",
            "d accord",
            "please",
        ).map { it.split(" ") }

    /** Removed only at the start of a clause ("tu peux mettre le son à 40"). */
    private val LEADING =
        listOf(
            "est ce que tu peux",
            "est ce que tu pourrais",
            "tu peux",
            "peux tu",
            "tu pourrais",
            "pourrais tu",
            "vas y",
            "allez",
            "alors",
            "euh",
            "bon",
        ).map { it.split(" ") }

    fun strip(tokens: List<Token>): List<Token> = stripLeading(removeAnywhere(tokens))

    private fun removeAnywhere(tokens: List<Token>): List<Token> {
        val kept = mutableListOf<Token>()
        var index = 0
        while (index < tokens.size) {
            val filler = ANYWHERE.firstOrNull { startsWith(tokens, index, it) }
            if (filler == null) kept += tokens[index]
            index += filler?.size ?: 1
        }
        return kept
    }

    private tailrec fun stripLeading(tokens: List<Token>): List<Token> {
        val filler = LEADING.firstOrNull { startsWith(tokens, 0, it) } ?: return tokens
        return stripLeading(tokens.drop(filler.size))
    }

    private fun startsWith(
        tokens: List<Token>,
        index: Int,
        words: List<String>,
    ): Boolean = index + words.size <= tokens.size && words.indices.all { tokens[index + it].key == words[it] }
}
