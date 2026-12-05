package dev.vizyovoice.domain.model

/** One verse: Uthmani Arabic text, French meaning (Hamidullah) and the reciter's audio. */
data class Ayah(
    val number: Int,
    val arabic: String,
    val french: String,
    val audioUrl: String,
)

data class Surah(
    val number: Int,
    /** Arabic name, as shown on screen ("سُورَةُ يسٓ"). */
    val arabicName: String,
    /** Usual transliteration ("Yaseen"). */
    val name: String,
    val ayahs: List<Ayah>,
)
