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
    private const val RESULT_WINDOW = 12_000
    private val video = Regex(""""videoRenderer":\{"videoId":"($ID)"""")
    private val runTitle = Regex(""""title":\{"runs":\[\{"text":"((?:[^"\\]|\\.)*)"""")
    private val channel = Regex(""""channelRenderer":\{"channelId":"(UC[A-Za-z0-9_-]{22})"""")
    private val entry = Regex("""<entry>(.*?)</entry>""", RegexOption.DOT_MATCHES_ALL)
    private val entryId = Regex("""<yt:videoId>($ID)</yt:videoId>""")
    private val entryTitle = Regex("""<title>(.*?)</title>""", RegexOption.DOT_MATCHES_ALL)
    private val entryViews = Regex("""<media:statistics views="(\d+)"""")
    private val entryDate = Regex("""<published>(\d{4})-(\d{2})-(\d{2})""")
    private val entryAuthor = Regex("""<author>\s*<name>(.*?)</name>""", RegexOption.DOT_MATCHES_ALL)
    private val owner = Regex(""""ownerText":\{"runs":\[\{"text":"((?:[^"\\]|\\.)*)"""")
    private val viewCount = Regex(""""viewCountText":\{"simpleText":"((?:[^"\\]|\\.)*)"""")
    private val publishedTime = Regex(""""publishedTimeText":\{"simpleText":"((?:[^"\\]|\\.)*)"""")
    private val length = Regex(""""lengthText":\{"accessibility":.{0,300}?"simpleText":"([0-9:]+)"""")
    private const val MAX_RESULTS = 24
    private const val YEAR = 1
    private const val MONTH = 2
    private const val DAY = 3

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

    /**
     * Every regular video of a search results page, in YouTube's order, with its channel, views, age and length
     * when the page gives them. Each video's fields are read only up to the next video.
     */
    fun videos(html: String): List<FoundVideo> {
        val starts = video.findAll(html).take(MAX_RESULTS).toList()
        return starts
            .mapIndexed { i, match ->
                val end = starts.getOrNull(i + 1)?.range?.first ?: minOf(html.length, match.range.last + RESULT_WINDOW)
                val window = html.substring(match.range.last, end)

                fun field(regex: Regex) =
                    regex
                        .find(window)
                        ?.groupValues
                        ?.get(1)
                        ?.let(::decodeJsonString)
                        .orEmpty()
                FoundVideo(
                    id = match.groupValues[1],
                    title = field(runTitle),
                    channel = field(owner).trim(),
                    views = viewsOf(field(viewCount)),
                    published = field(publishedTime),
                    duration = field(length),
                )
            }.distinctBy { it.id }
    }

    /** "294 818 vues" -> 294818, "Aucune vue" -> 0; null when there is no count (a live stream). */
    internal fun viewsOf(text: String): Long? =
        when {
            text.isBlank() -> null
            text.startsWith("Aucune") -> 0
            else -> text.filter(Char::isDigit).toLongOrNull()
        }

    /** Latest uploads of a channel RSS feed (15 at most, newest first), Shorts left out. */
    fun uploads(feed: String): List<FoundVideo> =
        entry
            .findAll(feed)
            .mapNotNull { e ->
                val body = e.groupValues[1]
                val id = entryId.find(body)?.groupValues?.get(1) ?: return@mapNotNull null
                if ("/shorts/" in body) return@mapNotNull null
                val date = entryDate.find(body)?.groupValues
                FoundVideo(
                    id = id,
                    title =
                        entryTitle
                            .find(body)
                            ?.groupValues
                            ?.get(1)
                            ?.let(::decodeXml)
                            .orEmpty(),
                    channel =
                        entryAuthor
                            .find(feed)
                            ?.groupValues
                            ?.get(1)
                            ?.let(::decodeXml)
                            .orEmpty(),
                    views =
                        entryViews
                            .find(body)
                            ?.groupValues
                            ?.get(1)
                            ?.toLongOrNull(),
                    published = date?.let { "${it[DAY]}/${it[MONTH]}/${it[YEAR]}" }.orEmpty(),
                )
            }.toList()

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
