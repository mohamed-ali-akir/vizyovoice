package dev.vizyovoice.domain

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Ayah
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.model.Surah
import dev.vizyovoice.domain.port.outbound.QuranPort
import dev.vizyovoice.domain.service.AssistantActions
import dev.vizyovoice.domain.service.CommandExecutor
import dev.vizyovoice.domain.service.CommandValidator
import dev.vizyovoice.domain.service.FeedbackHub
import dev.vizyovoice.domain.service.QuranService
import dev.vizyovoice.domain.service.ShowOnScreenService
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class QuranTest {
    private val ikhlas =
        Surah(112, "الإخلاص", "Al-Ikhlaas", (1..4).map { Ayah(it, "آية $it", "verset $it", "https://cdn/$it.mp3") })

    private val recitation = FakeRecitation()
    private var online = true
    private val service = QuranService(QuranPort { if (online && it == 112) ikhlas else null }, recitation)

    @Test
    fun `a surah is recited from the asked verse`(): Unit =
        runBlocking {
            service.run(Command.Recite(112)) shouldBe Outcome.Success("Récitation de la sourate Al-Ikhlaas (112)")
            recitation.playing shouldBe (112 to 1)
            service.run(Command.Recite(112, 3)) shouldBe Outcome.Success("Récitation de la sourate Al-Ikhlaas (112), à partir du verset 3")
            recitation.playing shouldBe (112 to 3)
        }

    @Test
    fun `no network, a verse past the end or a refused screen are clear failures`(): Unit =
        runBlocking {
            service.run(Command.Recite(112, 5)) shouldBe Outcome.Failure(DomainError.AyahInvalid(5, 4))
            recitation.ok = false
            service.run(Command.Recite(112)) shouldBe Outcome.Failure(DomainError.RecitationUnavailable)
            online = false
            service.run(Command.Recite(112)) shouldBe Outcome.Failure(DomainError.QuranUnavailable)
            recitation.playing shouldBe null
        }

    @Test
    fun `pause ends a recitation, and goes to the video when nothing is recited`(): Unit =
        runBlocking {
            val log = DeviceLog()
            val executor =
                CommandExecutor(
                    FakeVolume(50, log),
                    FakeLauncher(log = log),
                    FakeMedia(log),
                    FakeTimer(log),
                    InMemoryStorage(),
                    CommandValidator(),
                    FakeVideoFinder(),
                    service,
                )
            val available = AvailableActions(emptySet(), emptySet())
            executor.execute(listOf(Command.Recite(112)), available).phrases shouldBe listOf("Récitation de la sourate Al-Ikhlaas (112)")
            executor.execute(listOf(Command.Media(MediaAction.PAUSE)), available).phrases shouldBe listOf("Récitation arrêtée")
            log.calls shouldBe emptyList()
            executor.execute(listOf(Command.Media(MediaAction.PAUSE)), available)
            log.calls shouldBe listOf("media:PAUSE")
        }

    @Test
    fun `reprends closes a full-screen window, then plays the video`(): Unit =
        runBlocking {
            val log = DeviceLog()
            val screen = FakeScreen()
            val executor =
                CommandExecutor(
                    FakeVolume(50, log),
                    FakeLauncher(log = log),
                    FakeMedia(log),
                    FakeTimer(log),
                    InMemoryStorage(),
                    CommandValidator(),
                    FakeVideoFinder(),
                    AssistantActions.of(service, ShowOnScreenService(screen, FeedbackHub(FakeOverlay()))),
                )
            executor.execute(listOf(Command.Media(MediaAction.PLAY)), AvailableActions(emptySet(), emptySet()))
            screen.shown shouldBe listOf("dismiss")
            log.calls shouldBe listOf("media:PLAY")
        }

    @Test
    fun `the validator refuses a surah number outside 1 to 114`() {
        val validator = CommandValidator()
        val available = AvailableActions(emptySet(), emptySet())
        validator.validate(Command.Recite(115), available) shouldBe Outcome.Failure(DomainError.SurahInvalid(115))
        validator.validate(Command.Recite(36, 0), available) shouldBe Outcome.Failure(DomainError.SurahInvalid(36))
        validator.validate(Command.Recite(36), available) shouldBe Outcome.Success(Command.Recite(36))
    }
}
