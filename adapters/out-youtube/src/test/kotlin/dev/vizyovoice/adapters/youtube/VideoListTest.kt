package dev.vizyovoice.adapters.youtube

import dev.vizyovoice.domain.port.outbound.FoundVideo
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

/** The numbered grid's lists: a real search page (3 results, December 2026) and a channel feed. */
class VideoListTest {
    private val searchPage = checkNotNull(javaClass.getResource("/search-3.html")).readText()

    private fun finder(
        search: String = searchPage,
        feed: String = FEED,
        channels: String = """"channelRenderer":{"channelId":"UCX6OQ3DkcsbYNE6H8uQQuVA","title"""",
    ) = YouTubeVideoFinder(
        MockEngine { request ->
            when {
                request.url.encodedPath == "/feeds/videos.xml" -> respond(feed)
                request.url.parameters["sp"] != null -> respond(channels)
                else -> respond(search)
            }
        },
    )

    @Test
    fun `a search page gives every video with its channel, views, age and length`(): Unit =
        runBlocking {
            finder().list("recette couscous", fromChannel = false) shouldBe
                listOf(
                    FoundVideo(
                        "IHahvZ2qvok",
                        "le secret du couscous comme au Maroc - le vrai goût traditionnel !",
                        "Cuisiner Ensemble",
                        294_818,
                        "il y a 9 m.",
                        "19:12",
                    ),
                    FoundVideo(
                        "74hSzd6Jsy8",
                        "Préparation du Couscous royal (recette à l'agneau, poulet, merguez, légumes)",
                        "100% GOURMAND",
                        157_564,
                        "il y a 2 a",
                        "12:58",
                    ),
                    FoundVideo(
                        "kcFtO0X1qh8",
                        "MON COUSCOUS -- BERBOUCHA IS LOVE -- FOOD IS LOVE",
                        "Food is Love",
                        970_667,
                        "il y a 5 a",
                        "12:20",
                    ),
                )
        }

    @Test
    fun `a channel gives its latest uploads without Shorts, with views and date`(): Unit =
        runBlocking {
            finder().list("MrBeast", fromChannel = true) shouldBe
                listOf(
                    FoundVideo("6C-xmYnZ_Rc", "J'ai construit 100 maisons & les ai données", "MrBeast", 1_234_567, "03/12/2026"),
                    FoundVideo("MxRpi8BEN4Q", "Plus ancienne", "MrBeast", null, "20/11/2026"),
                )
        }

    @Test
    fun `an unknown channel falls back to a search, a broken page gives nothing`(): Unit =
        runBlocking {
            finder(channels = "<html></html>").list("inconnu", fromChannel = true).size shouldBe 3
            finder(search = "<html>changed</html>").list("x", fromChannel = false).shouldBeEmpty()
            YouTubeVideoFinder(MockEngine { respond("", HttpStatusCode.ServiceUnavailable) })
                .list("x", fromChannel = false)
                .shouldBeEmpty()
        }

    @Test
    fun `view counts in French`() {
        YouTubePages.viewsOf("294 818 vues") shouldBe 294_818
        YouTubePages.viewsOf("1 vue") shouldBe 1
        YouTubePages.viewsOf("Aucune vue") shouldBe 0
        YouTubePages.viewsOf("") shouldBe null
    }

    private companion object {
        const val FEED = """<?xml version="1.0" encoding="UTF-8"?>
<feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns:media="http://search.yahoo.com/mrss/" xmlns="http://www.w3.org/2005/Atom">
 <title>MrBeast</title>
 <author>
  <name>MrBeast</name>
 </author>
 <entry>
  <yt:videoId>34zsuyQn_W0</yt:videoId>
  <title>Short du jour</title>
  <link rel="alternate" href="https://www.youtube.com/shorts/34zsuyQn_W0"/>
  <published>2026-12-04T10:00:00+00:00</published>
 </entry>
 <entry>
  <yt:videoId>6C-xmYnZ_Rc</yt:videoId>
  <title>J&#39;ai construit 100 maisons &amp; les ai données</title>
  <link rel="alternate" href="https://www.youtube.com/watch?v=6C-xmYnZ_Rc"/>
  <published>2026-12-03T17:00:00+00:00</published>
  <media:group><media:community><media:statistics views="1234567"/></media:community></media:group>
 </entry>
 <entry>
  <yt:videoId>MxRpi8BEN4Q</yt:videoId>
  <title>Plus ancienne</title>
  <link rel="alternate" href="https://www.youtube.com/watch?v=MxRpi8BEN4Q"/>
  <published>2026-11-20T17:00:00+00:00</published>
 </entry>
</feed>"""
    }
}
