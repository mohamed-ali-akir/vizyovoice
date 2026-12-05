package dev.vizyovoice.adapters.youtube

import dev.vizyovoice.domain.port.outbound.FoundVideo
import dev.vizyovoice.domain.port.outbound.VideoFinderPort
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.cancellation.CancellationException

/**
 * Finds the video to play without an API key:
 * - "first result": the first regular video of the YouTube search page;
 * - "latest of a channel": the channel found by a channel-filtered search, then its official RSS feed.
 * Any failure (network, timeout, page format) gives null: the domain then opens the search page instead.
 */
class YouTubeVideoFinder(
    engine: HttpClientEngine,
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
) : VideoFinderPort {
    private val client =
        HttpClient(engine) {
            expectSuccess = false
            defaultRequest {
                header(HttpHeaders.UserAgent, USER_AGENT)
                header(HttpHeaders.AcceptLanguage, "fr-FR,fr;q=0.9")
                // EU consent: "reject all", the most private choice, so YouTube serves results directly.
                header(HttpHeaders.Cookie, "SOCS=CAI")
            }
        }

    override suspend fun find(
        query: String,
        latestFromChannel: Boolean,
    ): FoundVideo? =
        try {
            withTimeout(timeoutMillis) {
                if (latestFromChannel) latestOf(query) ?: firstResult(query) else firstResult(query)
            }
        } catch (_: TimeoutCancellationException) {
            null
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") _: Exception,
        ) {
            null
        }

    override suspend fun list(
        query: String,
        fromChannel: Boolean,
    ): List<FoundVideo> =
        try {
            withTimeout(timeoutMillis) {
                if (fromChannel) channelUploads(query).ifEmpty { allResults(query) } else allResults(query)
            }
        } catch (_: TimeoutCancellationException) {
            emptyList()
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") _: Exception,
        ) {
            emptyList()
        }

    private suspend fun allResults(query: String): List<FoundVideo> = search(query)?.let(YouTubePages::videos).orEmpty()

    private suspend fun channelUploads(channelName: String): List<FoundVideo> {
        val channelId = search(channelName, CHANNELS_ONLY)?.let(YouTubePages::firstChannelId) ?: return emptyList()
        val feed = client.get("$BASE/feeds/videos.xml") { parameter("channel_id", channelId) }.textOrNull()
        return feed?.let(YouTubePages::uploads).orEmpty()
    }

    private suspend fun firstResult(query: String): FoundVideo? = search(query)?.let(YouTubePages::firstVideo)

    private suspend fun latestOf(channelName: String): FoundVideo? {
        val channelId = search(channelName, CHANNELS_ONLY)?.let(YouTubePages::firstChannelId) ?: return null
        val feed = client.get("$BASE/feeds/videos.xml") { parameter("channel_id", channelId) }.textOrNull()
        return feed?.let(YouTubePages::latestUpload)
    }

    private suspend fun search(
        query: String,
        filter: String? = null,
    ): String? =
        client
            .get("$BASE/results") {
                parameter("search_query", query)
                parameter("hl", "fr")
                parameter("gl", "FR")
                filter?.let { parameter("sp", it) }
            }.textOrNull()

    private suspend fun HttpResponse.textOrNull(): String? = if (status.isSuccess()) bodyAsText() else null

    companion object {
        private const val BASE = "https://www.youtube.com"
        private const val DEFAULT_TIMEOUT_MILLIS = 6_000L

        /** Search filter "type: channel". */
        private const val CHANNELS_ONLY = "EgIQAg=="
        private const val USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36"

        fun create(): YouTubeVideoFinder = YouTubeVideoFinder(OkHttp.create())
    }
}
