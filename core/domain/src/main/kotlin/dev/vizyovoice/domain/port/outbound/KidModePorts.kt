package dev.vizyovoice.domain.port.outbound

import dev.vizyovoice.domain.model.KidMode
import dev.vizyovoice.domain.model.KidUsage

interface KidModeStorePort {
    suspend fun kidMode(): KidMode

    suspend fun saveKidMode(mode: KidMode)

    /** Null before the first counted minute. */
    suspend fun kidUsage(): KidUsage?

    suspend fun saveKidUsage(usage: KidUsage)
}

/** Whether a video or a song is playing in any app: true, false, or null when the device cannot tell. */
fun interface PlaybackStatePort {
    suspend fun isPlaying(): Boolean?
}
