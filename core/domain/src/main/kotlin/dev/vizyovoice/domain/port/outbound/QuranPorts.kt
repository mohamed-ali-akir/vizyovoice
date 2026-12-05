package dev.vizyovoice.domain.port.outbound

import dev.vizyovoice.domain.model.Surah

/** Text, translation and audio of the Quran. */
fun interface QuranPort {
    /** Surah [number] (1..114), or null when it cannot be read (no network and no cache). */
    suspend fun surah(number: Int): Surah?
}

/**
 * Plays a recitation on the projector, verse after verse, with the Arabic text and its French meaning full screen.
 * Any key of the remote, or "stop" by voice, ends it.
 */
interface RecitationPort {
    /** Starts in the background and returns at once: false when it cannot start (screen or audio refused). */
    suspend fun recite(
        surah: Surah,
        fromAyah: Int,
    ): Boolean

    /** @return true when a recitation was playing. */
    suspend fun stop(): Boolean
}
