package dev.vizyovoice.adapters.mawaqit

import dev.vizyovoice.domain.model.Prayer
import io.kotest.matchers.shouldBe
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class MawaqitPrayerTimesTest {
    @TempDir
    lateinit var dir: File

    private val page = javaClass.getResource("/mosque.html")!!.readText()
    private var requests = mutableListOf<String>()
    private var online = true
    private var now = 1_000L
    private var slug = "m-essalam-cs"

    private fun adapter() =
        MawaqitPrayerTimes(
            MockEngine { request ->
                requests += request.url.toString()
                if (online) respond(page, HttpStatusCode.OK) else respond("", HttpStatusCode.ServiceUnavailable)
            },
            slug = { slug },
            cacheFile = File(dir, "mawaqit.json"),
            nowMillis = { now },
        )

    @Test
    fun `reads the day from the mosque page, with Jumua, zone and Hijri adjustment`(): Unit =
        runBlocking {
            val times = adapter()
            val day = times.day(LocalDate.of(2026, 12, 4))!!

            day.times[Prayer.FAJR] shouldBe LocalTime.of(6, 51)
            day.times[Prayer.MAGHRIB] shouldBe LocalTime.of(16, 57)
            day.times[Prayer.ISHA] shouldBe LocalTime.of(18, 45)
            day.jumua shouldBe LocalTime.of(12, 45)
            times.zone() shouldBe ZoneId.of("Europe/Paris")
            times.hijriAdjustment() shouldBe -1
            times.mosqueName() shouldBe "Mosquée Essalam - CHALON-SUR-SAONE"
            requests shouldBe listOf("https://mawaqit.net/fr/m-essalam-cs")
        }

    @Test
    fun `serves the cache offline, even after a restart, and refreshes it after three days`(): Unit =
        runBlocking {
            adapter().day(LocalDate.of(2026, 12, 4))
            online = false
            val restarted = adapter()
            restarted.day(LocalDate.of(2026, 12, 1))!!.times[Prayer.FAJR] shouldBe LocalTime.of(6, 48)
            requests.size shouldBe 1

            now += 4 * 24 * 60 * 60 * 1000L
            restarted.day(LocalDate.of(2026, 12, 1))!!.times[Prayer.FAJR] shouldBe LocalTime.of(6, 48)
            requests.size shouldBe 2
        }

    @Test
    fun `another mosque triggers a new fetch`(): Unit =
        runBlocking {
            val times = adapter()
            times.day(LocalDate.of(2026, 12, 4))
            slug = "autre-mosquee"
            times.day(LocalDate.of(2026, 12, 4))
            requests.last() shouldBe "https://mawaqit.net/fr/autre-mosquee"
        }

    @Test
    fun `no network and no cache means no times`(): Unit =
        runBlocking {
            online = false
            adapter().day(LocalDate.of(2026, 12, 4)) shouldBe null
        }

    @Test
    fun `29 February missing from the timetable takes the 28th`(): Unit =
        runBlocking {
            val times = adapter()
            val leap = times.day(LocalDate.of(2028, 2, 29))!!
            leap.date shouldBe LocalDate.of(2028, 2, 29)
            leap.times shouldBe times.day(LocalDate.of(2028, 2, 28))!!.times
        }

    @Test
    fun `a failed fetch is not retried at every question`(): Unit =
        runBlocking {
            online = false
            val times = adapter()
            times.day(LocalDate.of(2026, 12, 4)) shouldBe null
            times.day(LocalDate.of(2026, 12, 4)) shouldBe null
            requests.size shouldBe 1
            now += 61_000L
            online = true
            times.day(LocalDate.of(2026, 12, 4))!!.times[Prayer.FAJR] shouldBe LocalTime.of(6, 51)
            requests.size shouldBe 2
        }

    @Test
    fun `with a stale copy, a failed refresh waits half an hour before trying again`(): Unit =
        runBlocking {
            val times = adapter()
            times.day(LocalDate.of(2026, 12, 4))
            online = false
            now += 4 * 24 * 60 * 60 * 1000L
            times.day(LocalDate.of(2026, 12, 4))!!.times[Prayer.FAJR] shouldBe LocalTime.of(6, 51)
            times.day(LocalDate.of(2026, 12, 4))!!.times[Prayer.FAJR] shouldBe LocalTime.of(6, 51)
            requests.size shouldBe 2
            now += 31 * 60 * 1000L
            times.day(LocalDate.of(2026, 12, 4))
            requests.size shouldBe 3
        }

    @Test
    fun `an unknown day or a page without timetable gives null`() {
        runBlocking { adapter().day(LocalDate.of(2026, 12, 25)) shouldBe null }
        MawaqitPage.parse("<html>pas de calendrier</html>", "x") shouldBe null
        MawaqitPage.parse("<script>var confData = {\"calendar\": []};</script>", "x") shouldBe null
    }

    @Test
    fun `an earlier mention of confData does not hide the real object`() {
        val mentioned = page.replaceFirst("<script", "<p>Voir confData {aide} ci-dessous</p><script")
        MawaqitPage.parse(mentioned, "m")!!.jumua shouldBe "12:45"
    }
}
