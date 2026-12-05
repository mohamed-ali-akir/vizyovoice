package dev.vizyovoice.adapters.rules

/**
 * The 114 surahs as French speakers say them ("Yassine", "la Fatiha", "Al Kahf", "sourate 36"). Names are compared
 * by a rough phonetic key, because speech recognition spells Arabic names in many ways ("Yasin", "Ya Sin", "Yassine").
 */
internal object SurahNames {
    /** Transliterations in surah order (alquran.cloud), index 0 = surah 1. */
    private val TRANSLITERATED =
        listOf(
            "Al-Faatiha",
            "Al-Baqara",
            "Aal-i-Imraan",
            "An-Nisaa",
            "Al-Maaida",
            "Al-An'aam",
            "Al-A'raaf",
            "Al-Anfaal",
            "At-Tawba",
            "Yunus",
            "Hud",
            "Yusuf",
            "Ar-Ra'd",
            "Ibrahim",
            "Al-Hijr",
            "An-Nahl",
            "Al-Israa",
            "Al-Kahf",
            "Maryam",
            "Taa-Haa",
            "Al-Anbiyaa",
            "Al-Hajj",
            "Al-Muminoon",
            "An-Noor",
            "Al-Furqaan",
            "Ash-Shu'araa",
            "An-Naml",
            "Al-Qasas",
            "Al-Ankaboot",
            "Ar-Room",
            "Luqman",
            "As-Sajda",
            "Al-Ahzaab",
            "Saba",
            "Faatir",
            "Yaseen",
            "As-Saaffaat",
            "Saad",
            "Az-Zumar",
            "Ghafir",
            "Fussilat",
            "Ash-Shura",
            "Az-Zukhruf",
            "Ad-Dukhaan",
            "Al-Jaathiya",
            "Al-Ahqaf",
            "Muhammad",
            "Al-Fath",
            "Al-Hujuraat",
            "Qaaf",
            "Adh-Dhaariyat",
            "At-Tur",
            "An-Najm",
            "Al-Qamar",
            "Ar-Rahmaan",
            "Al-Waaqia",
            "Al-Hadid",
            "Al-Mujaadila",
            "Al-Hashr",
            "Al-Mumtahana",
            "As-Saff",
            "Al-Jumu'a",
            "Al-Munaafiqoon",
            "At-Taghaabun",
            "At-Talaaq",
            "At-Tahrim",
            "Al-Mulk",
            "Al-Qalam",
            "Al-Haaqqa",
            "Al-Ma'aarij",
            "Nooh",
            "Al-Jinn",
            "Al-Muzzammil",
            "Al-Muddaththir",
            "Al-Qiyaama",
            "Al-Insaan",
            "Al-Mursalaat",
            "An-Naba",
            "An-Naazi'aat",
            "Abasa",
            "At-Takwir",
            "Al-Infitaar",
            "Al-Mutaffifin",
            "Al-Inshiqaaq",
            "Al-Burooj",
            "At-Taariq",
            "Al-A'laa",
            "Al-Ghaashiya",
            "Al-Fajr",
            "Al-Balad",
            "Ash-Shams",
            "Al-Lail",
            "Ad-Dhuhaa",
            "Ash-Sharh",
            "At-Tin",
            "Al-Alaq",
            "Al-Qadr",
            "Al-Bayyina",
            "Az-Zalzala",
            "Al-Aadiyaat",
            "Al-Qaari'a",
            "At-Takaathur",
            "Al-Asr",
            "Al-Humaza",
            "Al-Fil",
            "Quraish",
            "Al-Maa'un",
            "Al-Kawthar",
            "Al-Kaafiroon",
            "An-Nasr",
            "Al-Masad",
            "Al-Ikhlaas",
            "Al-Falaq",
            "An-Naas",
        )

    /** Common French names of a few surahs (Hamidullah titles). */
    private val FRENCH =
        mapOf(
            "ouverture" to 1,
            "prologue" to 1,
            "vache" to 2,
            "caverne" to 18,
            "royaute" to 67,
            "tout misericordieux" to 55,
            "misericordieux" to 55,
            "monotheisme pur" to 112,
            "aube naissante" to 113,
            "aube" to 89,
            "hommes" to 114,
            "evenement" to 56,
        )

    private val ARTICLES = setOf("al", "el", "la", "le", "les", "l", "an", "ar", "as", "at", "ash", "ad", "adh", "az", "aal", "i")

    private val BY_KEY: Map<String, Int> =
        TRANSLITERATED.withIndex().associate { (index, name) -> key(name.lowercase().replace(Regex("[^a-z]+"), " ")) to index + 1 }

    const val COUNT = 114

    /** For tests: no two surahs share a key. */
    internal fun allKeysDistinct(): Boolean = BY_KEY.size == COUNT

    /** Surah number for folded words ("yassine", "al kahf", "36", "la caverne"), or null. */
    fun number(words: String): Int? {
        val trimmed = words.trim()
        FrenchNumbers.parse(trimmed)?.let { return it.takeIf { n -> n in 1..COUNT } }
        FRENCH[withoutArticles(trimmed)]?.let { return it }
        return BY_KEY[key(trimmed)]
    }

    private fun withoutArticles(words: String): String = words.split(' ').dropWhile { it in ARTICLES }.joinToString(" ")

    /** "Al-Faatiha" and "la fatiha" -> "fatiha"; "Yaseen", "ya sin" and "yassine" -> "iasin". */
    internal fun key(words: String): String {
        var key = withoutArticles(words).replace(" ", "")
        listOf("ou" to "u", "oo" to "u", "ee" to "i", "y" to "i", "ph" to "f", "q" to "k", "c" to "k", "dh" to "d", "th" to "t")
            .forEach { (from, to) -> key = key.replace(from, to) }
        key = key.replace(Regex("(.)\\1+"), "$1")
        return key.trimEnd('e', 'h')
    }
}
