package dev.vizyovoice.adapters.rules

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class TextProcessingTest {
    @Test
    fun `folds case and accents and splits digits from letters`() {
        Tokenizer.keysOf("Éteins-toi à 1h30, ÇA SUFFIT !") shouldBe "eteins toi a 1 h 30 ca suffit"
    }

    @Test
    fun `token offsets point into the original text`() {
        val text = "Mets « Bonne nuit » !"
        val tokens = Tokenizer.segments(text).flatten()
        tokens.map { text.substring(it.start, it.end) } shouldContainExactly listOf("Mets", "Bonne", "nuit")
    }

    @Test
    fun `splits clauses on et, puis, ensuite and punctuation`() {
        ClauseSplitter.split("pause et lecture puis avance, recule. ensuite silence").map { it.keys } shouldContainExactly
            listOf("pause", "lecture", "avance", "recule", "silence")
    }

    @Test
    fun `keeps et inside quantities`() {
        ClauseSplitter.split("volume vingt et un et éteins dans une heure et demie").map { it.keys } shouldContainExactly
            listOf("volume vingt et un", "eteins dans une heure et demie")
    }

    @Test
    fun `drops politeness and leading request words`() {
        ClauseSplitter.split("est-ce que tu peux mettre pause s'il vous plaît, merci beaucoup").map { it.keys } shouldContainExactly
            listOf("mettre pause")
    }

    @Test
    fun `converts number words to digits`() {
        val cases =
            mapOf(
                "dix" to "10",
                "dix sept" to "17",
                "vingt" to "20",
                "vingt et un" to "21",
                "trente deux" to "32",
                "soixante dix" to "70",
                "soixante et onze" to "71",
                "soixante dix neuf" to "79",
                "quatre vingt" to "80",
                "quatre vingts" to "80",
                "quatre vingt un" to "81",
                "quatre vingt dix neuf" to "99",
                "cent" to "100",
                "cent vingt" to "120",
                "deux cents" to "200",
                "zero" to "0",
            )
        cases.forEach { (words, digits) -> FrenchNumbers.toDigits(words.split(" ")).single() shouldBe digits }
    }

    @Test
    fun `keeps lone articles and surrounding words`() {
        FrenchNumbers.toDigits("un peu plus fort".split(" ")) shouldContainExactly listOf("un", "peu", "plus", "fort")
        FrenchNumbers.toDigits("dans une heure".split(" ")) shouldContainExactly listOf("dans", "une", "heure")
        FrenchNumbers.toDigits("son a quarante et lance".split(" ")) shouldContainExactly listOf("son", "a", "40", "et", "lance")
    }
}
