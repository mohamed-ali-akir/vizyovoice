package dev.vizyovoice.adapters.rules

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SurahNamesTest {
    @Test
    fun `every surah has its own phonetic key`() {
        val keys = (1..SurahNames.COUNT).map { n -> (1..SurahNames.COUNT).count { SurahNames.number("$it") == n } }
        keys.all { it == 1 } shouldBe true
        SurahNames.allKeysDistinct() shouldBe true
    }

    @Test
    fun `French spellings, articles, numbers and French titles are understood`() {
        mapOf(
            "yassine" to 36,
            "yasin" to 36,
            "ya sin" to 36,
            "la fatiha" to 1,
            "al fatiha" to 1,
            "fatiha" to 1,
            "al kahf" to 18,
            "el kahf" to 18,
            "al moulk" to 67,
            "al mulk" to 67,
            "la royaute" to 67,
            "al baqara" to 2,
            "la vache" to 2,
            "ar rahman" to 55,
            "rahmane" to 55,
            "al ikhlas" to 112,
            "al falaq" to 113,
            "l aube naissante" to 113,
            "l aube" to 89,
            "al fajr" to 89,
            "les hommes" to 114,
            "an nas" to 114,
            "al waqia" to 56,
            "younous" to 10,
            "al imran" to 3,
            "36" to 36,
            "trente six" to 36,
        ).forEach { (spoken, number) -> (spoken to SurahNames.number(spoken)) shouldBe (spoken to number) }
        SurahNames.number("115") shouldBe null
        SurahNames.number("pizza") shouldBe null
    }
}
