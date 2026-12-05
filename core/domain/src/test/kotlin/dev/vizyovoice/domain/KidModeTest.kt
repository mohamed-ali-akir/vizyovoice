package dev.vizyovoice.domain

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KidMode
import dev.vizyovoice.domain.model.KidModeStatus
import dev.vizyovoice.domain.model.KidUsage
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.port.outbound.FoundVideo
import dev.vizyovoice.domain.port.outbound.KidModeStorePort
import dev.vizyovoice.domain.port.outbound.TimerPort
import dev.vizyovoice.domain.service.CommandExecutor
import dev.vizyovoice.domain.service.CommandValidator
import dev.vizyovoice.domain.service.FeedbackHub
import dev.vizyovoice.domain.service.KidModeService
import dev.vizyovoice.domain.service.KidSafeFinder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneOffset

class KidModeTest {
    private class MemoryStore(
        var mode: KidMode = KidMode(enabled = true, dailyMinutes = 15),
        var usage: KidUsage? = null,
        var broken: Boolean = false,
    ) : KidModeStorePort {
        override suspend fun kidMode() = mode

        override suspend fun saveKidMode(mode: KidMode) {
            check(!broken)
            this.mode = mode
        }

        override suspend fun kidUsage() = usage

        override suspend fun saveKidUsage(usage: KidUsage) {
            this.usage = usage
        }
    }

    private val store = MemoryStore()
    private var playing: Boolean? = true
    private val log = DeviceLog()
    private val speech = FakeSpeech()
    private val overlay = FakeOverlay()

    // 5 December 2026, 16:00 UTC.
    private val start = Instant.parse("2026-12-05T16:00:00Z")
    private val clock = FakeClock(start.toEpochMilli())
    private var timerWorks = true
    private val timer =
        object : TimerPort {
            override suspend fun schedule(minutes: Int): Boolean {
                log.calls += "timer:$minutes"
                return timerWorks
            }
        }
    private val service = KidModeService(store, { playing }, timer, FakeMedia(log), FeedbackHub(overlay, speech), clock) { ZoneOffset.UTC }

    private fun minute(n: Long): Instant = start.plusSeconds(n * 60)

    @Test
    fun `a minute counts once, only while something plays or when the device cannot tell`(): Unit =
        runBlocking {
            service.tick(minute(0)) shouldBe 1
            service.tick(minute(0).plusSeconds(20)) shouldBe null
            playing = false
            service.tick(minute(1)) shouldBe null
            playing = null
            service.tick(minute(2)) shouldBe 2
            store.usage shouldBe KidUsage(java.time.LocalDate.of(2026, 12, 5), 2)
        }

    @Test
    fun `the warning comes 5 minutes before the end, then the projector goes to sleep, again if turned back on`(): Unit =
        runBlocking {
            (0L until 10).forEach { service.tick(minute(it)) }
            speech.said shouldBe listOf("Encore 5 minutes d'écran pour aujourd'hui.")
            (10L until 15).forEach { service.tick(minute(it)) }
            speech.said.last() shouldBe "C'est fini pour aujourd'hui. Le projecteur s'éteint dans une minute."
            log.calls shouldBe listOf("timer:1")
            // Still playing a minute later: the timer already asked is left alone.
            service.tick(minute(15))
            log.calls shouldBe listOf("timer:1")
            // Turned back on later in the evening: asked again (2 minutes after the last request at the earliest).
            service.tick(minute(40))
            log.calls shouldBe listOf("timer:1", "timer:1")
            overlay.shown.size shouldBe 3
        }

    @Test
    fun `without the sleep timer the parents are told and each minute played is paused`(): Unit =
        runBlocking {
            timerWorks = false
            (0L until 15).forEach { service.tick(minute(it)) }
            speech.said.last() shouldBe
                "C'est fini pour aujourd'hui. La veille est impossible (service d'accessibilité coupé) : la vidéo est mise en pause."
            service.tick(minute(15))
            log.calls shouldBe listOf("timer:1", "media:PAUSE", "media:PAUSE")
        }

    @Test
    fun `an unreadable disk keeps the last settings read, it never switches kid mode off`(): Unit =
        runBlocking {
            var unreadable = false
            val flaky =
                object : KidModeStorePort by store {
                    override suspend fun kidMode(): KidMode = if (unreadable) error("disk") else store.mode
                }
            val cached = KidModeService(flaky, { true }, timer, FakeMedia(log), FeedbackHub(overlay), clock) { ZoneOffset.UTC }
            // Never read yet: the defaults (off).
            unreadable = true
            cached.settings() shouldBe KidMode()
            unreadable = false
            cached.settings().enabled shouldBe true
            unreadable = true
            cached.settings() shouldBe store.mode
        }

    @Test
    fun `in kid mode a video never falls back to YouTube's own search`(): Unit =
        runBlocking {
            val finder = FakeVideoFinder(log = log)
            val mode = KidMode(enabled = true, channels = listOf("Cuisine Ensemble"))
            val executor =
                CommandExecutor(
                    FakeVolume(log = log),
                    FakeLauncher(log = log),
                    FakeMedia(log),
                    FakeTimer(log),
                    InMemoryStorage(),
                    CommandValidator(),
                    KidSafeFinder(finder) { mode },
                )
            executor.execute(listOf(Command.PlayVideo("chats")), allApps).failure shouldBe DomainError.ChannelsOnly
            executor.execute(listOf(Command.Search(KnownApp.YOUTUBE, "chats")), allApps).failure shouldBe DomainError.ChannelsOnly
            log.calls.none { it.startsWith("search") } shouldBe true
        }

    @Test
    fun `a new day starts from zero, and nothing counts when kid mode is off`(): Unit =
        runBlocking {
            store.usage = KidUsage(java.time.LocalDate.of(2026, 12, 4), 300)
            service.tick(minute(0)) shouldBe 1
            store.mode = store.mode.copy(enabled = false)
            service.tick(minute(1)) shouldBe null
            service.status() shouldBe KidModeStatus(store.mode, 1)
        }

    @Test
    fun `settings are cleaned and bounded`(): Unit =
        runBlocking {
            val saved = service.save(KidMode(true, 90, listOf(" Cuisine Ensemble ", "cuisine-ensemble", "", "Oum Walid")))
            saved shouldBe Outcome.Success(KidModeStatus(KidMode(true, 90, listOf("Cuisine Ensemble", "Oum Walid")), 0))
            (service.save(KidMode(true, 5)) as Outcome.Failure).error::class shouldBe DomainError.KidModeInvalid::class
            (service.save(KidMode(true, 60, List(21) { "c$it" })) as Outcome.Failure).error::class shouldBe
                DomainError.KidModeInvalid::class
            (service.save(KidMode(true, 60, listOf("!!!"))) as Outcome.Failure).error::class shouldBe DomainError.KidModeInvalid::class
            store.broken = true
            service.save(KidMode(true, 60)) shouldBe Outcome.Failure(DomainError.StorageUnavailable)
        }

    @Test
    fun `voice searches keep the chosen channels only, accents and spaces ignored`(): Unit =
        runBlocking {
            val finder = FakeVideoFinder()
            val chats = FoundVideo("aaaaaaaaaaa", "Chats", channel = "Zoo TV")
            val recipe = FoundVideo("bbbbbbbbbbb", "Couscous", channel = "Cuisine Ensemble")
            finder.found = chats
            finder.listed = listOf(chats, recipe)
            var mode = KidMode(enabled = true, channels = listOf("cuisine ensemble"))
            val safe = KidSafeFinder(finder) { mode }
            safe.list("x", fromChannel = false) shouldBe listOf(recipe)
            safe.find("x", latestFromChannel = false) shouldBe recipe
            mode = mode.copy(channels = listOf("Télé Éveil"))
            safe.find("x", latestFromChannel = true) shouldBe null
            mode = mode.copy(enabled = false)
            safe.find("x", latestFromChannel = false) shouldBe chats
            safe.list("x", fromChannel = false) shouldBe listOf(chats, recipe)
        }
}
