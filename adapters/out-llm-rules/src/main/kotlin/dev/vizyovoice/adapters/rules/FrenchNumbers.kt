package dev.vizyovoice.adapters.rules

/** Converts French number words ("soixante et onze", "quatre vingt dix") to digits, on folded words. */
internal object FrenchNumbers {
    private const val HUNDRED = 100
    private const val SCORE = 20
    private const val LAST_UNIT = 9

    private val UNITS =
        mapOf(
            "zero" to 0,
            "un" to 1,
            "une" to 1,
            "deux" to 2,
            "trois" to 3,
            "quatre" to 4,
            "cinq" to 5,
            "six" to 6,
            "sept" to 7,
            "huit" to 8,
            "neuf" to 9,
            "dix" to 10,
            "onze" to 11,
            "douze" to 12,
            "treize" to 13,
            "quatorze" to 14,
            "quinze" to 15,
            "seize" to 16,
        )
    private val TENS =
        mapOf(
            "vingt" to 20,
            "vingts" to 20,
            "trente" to 30,
            "quarante" to 40,
            "cinquante" to 50,
            "soixante" to 60,
        )
    private val HUNDREDS = setOf("cent", "cents")
    private val AFTER_ET = setOf("un", "une", "onze")

    /** "un" and "une" alone are articles far more often than numbers ("un peu plus fort"): they stay words. */
    private val LONE_ARTICLES = setOf("un", "une")

    /** Regex for a small number up to 99, in digits or words ("18", "dix huit", "vingt et une"): hours and minutes. */
    val SMALL: String by lazy {
        val word = (UNITS.keys + TENS.keys).sortedByDescending { it.length }.joinToString("|")
        "(?:\\d{1,2}|(?:$word)(?: (?:et )?(?:$word)){0,2})"
    }

    /** "dix huit" → 18, "30" → 30; null when [words] are not one number. */
    fun parse(words: String): Int? = if (words in LONE_ARTICLES) 1 else toDigits(words.split(' ')).singleOrNull()?.toIntOrNull()

    /** Digits or a number word that can start a number ("trente", "2", "une"). */
    fun startsNumber(word: String?): Boolean =
        word != null && ((word.isNotEmpty() && word.all(Char::isDigit)) || word in UNITS || word in TENS || word in HUNDREDS)

    fun toDigits(words: List<String>): List<String> {
        val result = mutableListOf<String>()
        var index = 0
        while (index < words.size) {
            val end = runEnd(words, index)
            val run = words.subList(index, end)
            if (run.isEmpty() || (run.size == 1 && run.single() in LONE_ARTICLES)) {
                result += words[index]
                index++
            } else {
                result += valueOf(run).toString()
                index = end
            }
        }
        return result
    }

    /** True for "vingt" … "soixante": the words after which "et un" / "et onze" continue the number. */
    fun isTens(word: String?): Boolean = word in TENS

    fun canFollowEt(word: String?): Boolean = word in AFTER_ET

    private fun isNumberWord(word: String): Boolean = word in UNITS || word in TENS || word in HUNDREDS

    /** End (exclusive) of the run of number words starting at [start]; equals [start] when there is none. */
    private fun runEnd(
        words: List<String>,
        start: Int,
    ): Int {
        var end = start
        while (end < words.size && continuesRun(words, start, end)) end++
        return end
    }

    private fun continuesRun(
        words: List<String>,
        start: Int,
        index: Int,
    ): Boolean {
        val word = words[index]
        if (isNumberWord(word)) return true
        return word == "et" && index > start && isTens(words[index - 1]) && canFollowEt(words.getOrNull(index + 1))
    }

    private fun valueOf(run: List<String>): Int = run.filter { it != "et" }.fold(0, ::combine)

    private fun combine(
        total: Int,
        word: String,
    ): Int {
        val unit = total % HUNDRED
        return when {
            word in HUNDREDS -> maxOf(total, 1) * HUNDRED

            // "quatre vingt": the unit before "vingt" multiplies it.
            TENS[word] == SCORE && unit in 2..LAST_UNIT -> total - unit + unit * SCORE

            else -> total + (UNITS[word] ?: TENS.getValue(word))
        }
    }
}
