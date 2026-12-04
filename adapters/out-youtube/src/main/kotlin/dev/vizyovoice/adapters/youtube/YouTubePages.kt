package dev.vizyovoice.adapters.youtube

import dev.vizyovoice.domain.port.outbound.FoundVideo
import kotlinx.serialization.json.Json

/**
 * Reads the few fields we need from YouTube pages, without parsing them whole (search pages weigh
 * about 1.5 MB, the projector has 1 GB of RAM). Search pages are not an API: if YouTube changes them,
 * these functions return null and the domain falls back to opening the search page.
 */
internal object YouTubePages {
    private const val ID = "[A-Za-z0-9_-]{11}"
    private const val TITLE_WINDOW = 4_000
    private val video = Regex(""""videoRenderer":\{"videoId":"($ID)"""")
    private val runTitle = Regex(""""title":\{"runs":\[\{"text":"((?:[^"\\]|\\.)*)"""")
    private val channel = Regex(""""channelRenderer":\{"channelId":"(UC[A-Za-z0-9_-]{22})"""")
    private val entry = Regex("""<entry>(.*?)</entry>""", RegexOption.DOT_MATCHES_ALL)
    private val entryId = Regex("""<yt:videoId>($ID)</yt:videoId>""")
    private val entryTitle = Regex("""<title>(.*?)</title>""", RegexOption.DOT_MATCHES_ALL)

    /** First regular video of a search results page (Shorts, channels and playlists use other renderers). */
    fun firstVideo(html: String): FoundVideo? {
        val match = video.find(html) ?: return null
        val window = html.substring(match.range.last, minOf(html.length, match.range.last + TITLE_WINDOW))
        val title =
            runTitle
                .find(window)
                ?.groupValues
                ?.get(1)
                ?.let(::decodeJsonString)
                .orEmpty()
        return FoundVideo(match.groupValues[1], title)
    }

    /** Id of the first channel on a search page filtered on channels. */
    fun firstChannelId(html: String): String? = channel.find(html)?.groupValues?.get(1)

    /** Latest upload of a channel RSS feed (newest first), skipping Shorts when a regular video exists. */
    fun latestUpload(feed: String): FoundVideo? {
        val uploads =
            entry
                .findAll(feed)
                .mapNotNull { e ->
                    val body = e.groupValues[1]
                    val id = entryId.find(body)?.groupValues?.get(1) ?: return@mapNotNull null
                    val title =
                        entryTitle
                            .find(body)
                            ?.groupValues
                            ?.get(1)
                            ?.let(::decodeXml)
                            .orEmpty()
                    Upload(FoundVideo(id, title), isShort = "/shorts/" in body)
                }.toList()
        return (uploads.firstOrNull { !it.isShort } ?: uploads.firstOrNull())?.video
    }

    private data class Upload(
        val video: FoundVideo,
        val isShort: Boolean,
    )

    private fun decodeJsonString(raw: String): String = runCatching { Json.decodeFromString<String>("\"$raw\"") }.getOrDefault(raw)

    private fun decodeXml(text: String): String =
        text
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
}
