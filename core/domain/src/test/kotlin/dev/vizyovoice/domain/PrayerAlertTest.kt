package dev.vizyovoice.domain

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.AlertMode
import dev.vizyovoice.domain.model.Prayer
import dev.vizyovoice.domain.model.PrayerAlerts
import dev.vizyovoice.domain.service.FeedbackHub
import dev.vizyovoice.domain.service.PrayerAlertService
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class PrayerAlertTest {
    private val times = FakePrayerTimes()
    private val storage = InMemoryStorage()
    private val log = DeviceLog()
    private val screen = FakeScreen()
    private val overlay = FakeOverlay()
    private val speech = FakeSpeech()
    private val recitation = FakeRecitation()
    private val service = PrayerAlertService(times, storage, FakeMedia(log), recitation, screen, FeedbackHub(overlay, speech))

    private suspend fun tickAt(text: String): List<Prayer> =
        service.tick(
            LocalDateTime
                .parse(text)
                .atZone(FakePrayerTimes.PARIS)
                .toInstant(),
        )

    @Test
    fun `asr pauses the video, fills the screen and is said, once`(): Unit =
        runBlocking {
            tickAt("2026-12-04T14:34:01").shouldBeEmpty()
            tickAt("2026-12-04T14:35:01") shouldBe listOf(Prayer.ASR)
            log.calls shouldBe listOf("media:PAUSE")
            screen.shown shouldBe listOf("prayer Asr: 14 h 35 · dites « reprends » pour relancer la vidéo")
            speech.said shouldBe listOf("C'est l'heure de la prière. Asr.")
            // Shown full screen: no bubble on top of it.
            overlay.shown.shouldBeEmpty()
            tickAt("2026-12-04T14:36:01").shouldBeEmpty()
        }

    @Test
    fun `fajr is discreet by default, sunrise is off, a prayer can be turned off`(): Unit =
        runBlocking {
            tickAt("2026-12-04T06:48:30")
            tickAt("2026-12-04T06:49:30") shouldBe listOf(Prayer.FAJR)
            overlay.shown shouldBe listOf("Heure de la prière : Fajr (6 h 49)")
            speech.said.shouldBeEmpty()
            log.calls.shouldBeEmpty()
            tickAt("2026-12-04T08:06:30").shouldBeEmpty()

            service.save(PrayerAlerts(mapOf(Prayer.DHUHR to AlertMode.OFF))) shouldBe
                Outcome.Success(PrayerAlerts(mapOf(Prayer.DHUHR to AlertMode.OFF)))
            tickAt("2026-12-04T12:35:30").shouldBeEmpty()
            service.alerts().mode(Prayer.ASR) shouldBe AlertMode.FULL
        }

    @Test
    fun `after a pause of the hub it catches up five minutes, never more, and a clock going back replays nothing`(): Unit =
        runBlocking {
            tickAt("2026-12-04T14:30:00")
            tickAt("2026-12-04T14:39:00") shouldBe listOf(Prayer.ASR)
            tickAt("2026-12-04T16:50:00")
            tickAt("2026-12-04T17:10:00").shouldBeEmpty()
            tickAt("2026-12-04T14:36:00").shouldBeEmpty()
            tickAt("2026-12-04T14:37:00").shouldBeEmpty()
            // Set back before Asr: the minutes are lived again, Asr is not alerted a second time.
            tickAt("2026-12-04T14:33:00").shouldBeEmpty()
            tickAt("2026-12-04T14:34:00").shouldBeEmpty()
            tickAt("2026-12-04T14:35:00").shouldBeEmpty()
            screen.shown.size shouldBe 1
        }

    @Test
    fun `a timetable that comes back within five minutes still gives the alert`(): Unit =
        runBlocking {
            tickAt("2026-12-04T14:33:00")
            times.available = false
            tickAt("2026-12-04T14:35:00").shouldBeEmpty()
            times.available = true
            tickAt("2026-12-04T14:36:00") shouldBe listOf(Prayer.ASR)
        }

    @Test
    fun `a full alert ends a recitation first, a discreet one leaves it`(): Unit =
        runBlocking {
            recitation.playing = 36 to 1
            tickAt("2026-12-04T06:48:30")
            tickAt("2026-12-04T06:49:30") shouldBe listOf(Prayer.FAJR)
            recitation.playing shouldBe (36 to 1)
            tickAt("2026-12-04T12:34:30")
            tickAt("2026-12-04T12:35:30") shouldBe listOf(Prayer.DHUHR)
            recitation.playing shouldBe null
        }

    @Test
    fun `the first tick after a start does not alert a prayer already past, a failing screen falls back to the bubble`(): Unit =
        runBlocking {
            tickAt("2026-12-04T14:37:00").shouldBeEmpty()
            screen.works = false
            tickAt("2026-12-04T18:44:30")
            tickAt("2026-12-04T18:45:30") shouldBe listOf(Prayer.ISHA)
            overlay.shown shouldBe listOf("Heure de la prière : Icha (18 h 45)")
            speech.said shouldBe listOf("C'est l'heure de la prière. Icha.")
        }

    @Test
    fun `no timetable means no alert, a disk that cannot write is reported`(): Unit =
        runBlocking {
            times.available = false
            tickAt("2026-12-04T14:34:30")
            tickAt("2026-12-04T14:35:30").shouldBeEmpty()
            storage.failWrites = true
            service.save(PrayerAlerts()) shouldBe Outcome.Failure(DomainError.StorageUnavailable)
        }
}
