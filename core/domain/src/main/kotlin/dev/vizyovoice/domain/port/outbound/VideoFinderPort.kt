package dev.vizyovoice.domain.port.outbound

/** A video found on YouTube. [id] is the 11-character YouTube video id. */
data class FoundVideo(
    val id: String,
    val title: String,
)

/** Finds the video to play for a spoken request. Best effort: null when nothing usable was found. */
interface VideoFinderPort {
    suspend fun find(
        query: String,
        latestFromChannel: Boolean,
    ): FoundVideo?
}
