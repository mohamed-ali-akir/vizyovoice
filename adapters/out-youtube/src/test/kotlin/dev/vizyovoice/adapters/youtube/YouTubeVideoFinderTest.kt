package dev.vizyovoice.adapters.youtube

import dev.vizyovoice.domain.port.outbound.FoundVideo
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class YouTubeVideoFinderTest {
    private val requests = mutableListOf<HttpRequestData>()

    private fun finder(
        timeoutMillis: Long = 6_000,
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ) = YouTubeVideoFinder(
        MockEngine { request ->
            requests += request
            handler(request)
        },
        timeoutMillis,
    )

    /** Routes like youtube.com: channel-filtered search, plain search, RSS feed. */
    private fun youtube(
        search: String = SEARCH_PAGE,
        channels: String = CHANNEL_PAGE,
        feed: String = FEED,
    ) = finder { request ->
        val url = request.url
        when {
            url.encodedPath == "/feeds/videos.xml" -> respond(feed)
            url.parameters["sp"] != null -> respond(channels)
            else -> respond(search)
        }
    }

    @Test
    fun `first regular video of the search page, title decoded`(): Unit =
        runBlocking {
            youtube().find("vidéos de chats", latestFromChannel = false) shouldBe
                FoundVideo("9kv3yf5LJ4A", "Chats & chiens \"drôles\" 🤣")
        }

    @Test
    fun `asks the French results with the consent refused`(): Unit =
        runBlocking {
            youtube().find("vidéos de chats", latestFromChannel = false)

            val request = requests.single()
            request.url.host shouldBe "www.youtube.com"
            request.url.parameters["search_query"] shouldBe "vidéos de chats"
            request.url.parameters["hl"] shouldBe "fr"
            request.headers["Cookie"] shouldBe "SOCS=CAI"
        }

    @Test
    fun `latest upload of a channel skips Shorts`(): Unit =
        runBlocking {
            youtube().find("MrBeast", latestFromChannel = true) shouldBe
                FoundVideo("6C-xmYnZ_Rc", "J'ai construit 100 maisons & les ai données")

            requests.map { it.url.encodedPath } shouldContainExactly listOf("/results", "/feeds/videos.xml")
            requests.last().url.parameters["channel_id"] shouldBe "UCX6OQ3DkcsbYNE6H8uQQuVA"
            requests.first().url.parameters["sp"] shouldBe "EgIQAg=="
        }

    @Test
    fun `a channel with only Shorts gives its latest Short`(): Unit =
        runBlocking {
            val onlyShorts = FEED.replace("watch?v=", "shorts/")
            youtube(feed = onlyShorts).find("MrBeast", latestFromChannel = true)?.id shouldBe "34zsuyQn_W0"
        }

    @Test
    fun `unknown channel falls back to the first search result`(): Unit =
        runBlocking {
            youtube(channels = "<html>aucune chaîne</html>").find("une chaîne inconnue", latestFromChannel = true)?.id shouldBe
                "9kv3yf5LJ4A"
        }

    @Test
    fun `a page without any video gives null`(): Unit =
        runBlocking {
            youtube(search = """{"reelItemRenderer":{"videoId":"34zsuyQn_W0"}}""").find("chats", latestFromChannel = false) shouldBe null
        }

    @Test
    fun `server errors give null`(): Unit =
        runBlocking {
            finder { respond("", HttpStatusCode.TooManyRequests) }.find("chats", latestFromChannel = false) shouldBe null
        }

    @Test
    fun `network failures give null`(): Unit =
        runBlocking {
            finder { error("connection reset") }.find("chats", latestFromChannel = true) shouldBe null
        }

    @Test
    fun `slow answers give null after the timeout`(): Unit =
        runBlocking {
            finder(timeoutMillis = 50) {
                delay(1_000)
                respond(SEARCH_PAGE)
            }.find("chats", latestFromChannel = false) shouldBe null
        }

    @Test
    fun `the request url is built by Ktor, never by string concatenation of the query`(): Unit =
        runBlocking {
            youtube().find("chats & chiens ?sp=hack", latestFromChannel = false)

            requests.single().url.parameters["search_query"] shouldBe "chats & chiens ?sp=hack"
            requests.single().url.parameters["sp"] shouldBe null
            requests.single().url.toString() shouldContain "search_query=chats+%26+chiens+%3Fsp%3Dhack"
        }

    private companion object {
        // Trimmed copies of the structures found in real pages (December 2026).
        const val SEARCH_PAGE = """<html><script>var ytInitialData = {"contents":[
            {"adSlotRenderer":{"slotId":"ad"}},
            {"reelItemRenderer":{"videoId":"34zsuyQn_W0","headline":{"simpleText":"Short"}}},
            {"videoRenderer":{"videoId":"9kv3yf5LJ4A","thumbnail":{"thumbnails":[{"url":"https://i.ytimg.com/vi/9kv3yf5LJ4A/hq720.jpg?a=1&b=2"}]},
             "title":{"runs":[{"text":"Chats & chiens \"drôles\" 🤣"}]}}},
            {"videoRenderer":{"videoId":"GznezyFUwg0","title":{"runs":[{"text":"Deuxième"}]}}}
        ]};</script></html>"""

        const val CHANNEL_PAGE = """{"contents":[
            {"channelRenderer":{"channelId":"UCX6OQ3DkcsbYNE6H8uQQuVA","title":{"simpleText":"MrBeast"}}},
            {"channelRenderer":{"channelId":"UCbf2Ozi4BF34AY3t3rHj9IA","title":{"simpleText":"MrBeast Gaming"}}}
        ]}"""

        const val FEED = """<?xml version="1.0" encoding="UTF-8"?>
<feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns="http://www.w3.org/2005/Atom">
 <title>MrBeast</title>
 <link rel="alternate" href="https://www.youtube.com/channel/UCX6OQ3DkcsbYNE6H8uQQuVA"/>
 <entry>
  <yt:videoId>34zsuyQn_W0</yt:videoId>
  <title>Short du jour</title>
  <link rel="alternate" href="https://www.youtube.com/shorts/34zsuyQn_W0"/>
 </entry>
 <entry>
  <yt:videoId>6C-xmYnZ_Rc</yt:videoId>
  <title>J&#39;ai construit 100 maisons &amp; les ai données</title>
  <link rel="alternate" href="https://www.youtube.com/watch?v=6C-xmYnZ_Rc"/>
 </entry>
 <entry>
  <yt:videoId>MxRpi8BEN4Q</yt:videoId>
  <title>Plus ancienne</title>
  <link rel="alternate" href="https://www.youtube.com/watch?v=MxRpi8BEN4Q"/>
 </entry>
</feed>"""
    }
}
