package dev.vizyovoice.domain.port.outbound

/**
 * A video found on YouTube. [id] is the 11-character YouTube video id. [views] is null when YouTube does not say
 * (a live stream); [published] and [duration] are YouTube's own French text ("il y a 3 mois", "12:05").
 */
data class FoundVideo(
    val id: String,
    val title: String,
    val channel: String = "",
    val views: Long? = null,
    val published: String = "",
    val duration: String = "",
)

/** Finds videos for a spoken request. Best effort: null or empty when nothing usable was found. */
interface VideoFinderPort {
    suspend fun find(
        query: String,
        latestFromChannel: Boolean,
    ): FoundVideo?

    /** The videos of a search ([fromChannel] false) or the latest uploads of the channel named [query]. */
    suspend fun list(
        query: String,
        fromChannel: Boolean,
    ): List<FoundVideo>

    /** False when only some channels may be shown (kid mode): no fallback to YouTube's own, unfiltered search. */
    suspend fun allowsOpenSearch(): Boolean = true
}

/** One page of the numbered video grid shown on the projector. Numbers run across pages (9 to 16 on page 2). */
data class VideoPage(
    val title: String,
    val videos: List<Pair<Int, FoundVideo>>,
    val page: Int,
    val pageCount: Int,
    val byViews: Boolean,
)

/** The numbered grid on the projector ("mets la 5"); OK on a tile picks it too. */
interface VideoGridPort {
    suspend fun show(page: VideoPage): Boolean

    suspend fun close()

    /** False once closed, by the domain or by the remote's Back key. */
    suspend fun isShowing(): Boolean
}
