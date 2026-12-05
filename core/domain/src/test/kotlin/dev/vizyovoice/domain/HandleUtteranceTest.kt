package dev.vizyovoice.domain

import app.cash.turbine.test
import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.port.outbound.Interpretation
import dev.vizyovoice.domain.port.outbound.SearchResult
import dev.vizyovoice.domain.service.AvailableActionsProvider
import dev.vizyovoice.domain.service.CommandExecutor
import dev.vizyovoice.domain.service.CommandPipeline
import dev.vizyovoice.domain.service.CommandValidator
import dev.vizyovoice.domain.service.ExecuteCommandService
import dev.vizyovoice.domain.service.FeedbackHub
import dev.vizyovoice.domain.service.HandleUtteranceService
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class HandleUtteranceTest {
    private val log = DeviceLog()
    private val volume = FakeVolume(current = 50, log = log)
    private val launcher = FakeLauncher(log = log)
    private val media = FakeMedia(log)
    private val timer = FakeTimer(log)
    private val overlay = FakeOverlay()
    private val storage = InMemoryStorage()
    private val interpreter = FakeInterpreter(Interpretation.NotUnderstood())
    private val validator = CommandValidator()
    private val speech = FakeSpeech()
    private val hub = FeedbackHub(overlay, speech)
    private val available = AvailableActionsProvider(launcher, storage)
    private val pipeline =
        CommandPipeline(storage, validator, CommandExecutor(volume, launcher, media, timer, storage, validator, FakeVideoFinder()), hub)
    private val handle = HandleUtteranceService(interpreter, available, pipeline)
    private val execute = ExecuteCommandService(available, pipeline)

    private fun understood(
        vararg commands: Command,
        offline: Boolean = false,
    ) {
        interpreter.answer = Interpretation.Understood(commands.toList(), offline)
    }

    @Test
    fun `commands run in order and the feedback summarizes them in French`() =
        runTest {
            understood(Command.AdjustVolume(10), Command.LaunchApp(KnownApp.YOUTUBE))

            val feedback = handle("mets le son un peu plus fort et lance YouTube")

            log.calls shouldContainExactly listOf("volume:60", "launch:YOUTUBE")
            feedback.success shouldBe true
            feedback.message shouldBe "Volume 60 %, YouTube lancé"
            feedback.executed shouldContainExactly listOf(Command.AdjustVolume(10), Command.LaunchApp(KnownApp.YOUTUBE))
            feedback.offline shouldBe false
            feedback.utterance shouldBe "mets le son un peu plus fort et lance YouTube"
            overlay.shown shouldContainExactly listOf("Volume 60 %, YouTube lancé")
        }

    @Test
    fun `an app launch made useless by a search or playback in that app is skipped`() =
        runTest {
            understood(
                Command.LaunchApp(KnownApp.YOUTUBE),
                Command.LaunchApp(KnownApp.NETFLIX),
                Command.Search(KnownApp.YOUTUBE, "chats"),
            )

            val feedback = handle("ouvre youtube et netflix et cherche des chats")

            log.calls shouldContainExactly listOf("launch:NETFLIX", "search:YOUTUBE:chats")
            feedback.executed shouldContainExactly listOf(Command.LaunchApp(KnownApp.NETFLIX), Command.Search(KnownApp.YOUTUBE, "chats"))
        }

    @Test
    fun `playing a video makes a YouTube launch useless`() =
        runTest {
            understood(Command.LaunchApp(KnownApp.YOUTUBE), Command.PlayVideo("MrBeast", latestFromChannel = true))

            handle("lance la dernière vidéo de MrBeast")

            log.calls.none { it == "launch:YOUTUBE" } shouldBe true
        }

    @Test
    fun `relative volume is clamped to 0-100`() =
        runTest {
            volume.current = 90
            understood(Command.AdjustVolume(30))
            handle("plus fort").message shouldBe "Volume 100 %"
            volume.current = 5
            understood(Command.AdjustVolume(-30))
            handle("moins fort").message shouldBe "Son coupé"
        }

    @Test
    fun `the feedback announces the level the device actually applied`() =
        runTest {
            volume.steps = 15
            understood(Command.SetVolume(62))
            handle("volume 62").message shouldBe "Volume 60 %"
            understood(Command.AdjustVolume(5))
            handle("plus fort").message shouldBe "Volume 67 %"
        }

    @Test
    fun `offline interpretation is flagged in the feedback`() =
        runTest {
            understood(Command.Media(MediaAction.PAUSE), offline = true)
            val feedback = handle("pause")
            feedback.offline shouldBe true
            feedback.message shouldBe "Pause (mode hors ligne)"
        }

    @Test
    fun `an invalid command rejects the whole sentence and nothing runs`() =
        runTest {
            understood(Command.SetVolume(40), Command.LaunchApp(KnownApp.KODI))
            val feedback = handle("son à 40 et lance kodi")
            log.calls.shouldBeEmpty()
            feedback.success shouldBe false
            feedback.error shouldBe DomainError.AppNotInstalled(KnownApp.KODI)
            feedback.message shouldBe "Kodi n'est pas installée sur le projecteur."
        }

    @Test
    fun `more than five commands are refused`() =
        runTest {
            understood(*Array(6) { Command.Media(MediaAction.PLAY) })
            handle("six fois lecture").error shouldBe DomainError.TooManyCommands(6)
            log.calls.shouldBeEmpty()
        }

    @Test
    fun `execution stops at the first device failure and reports what was done`() =
        runTest {
            launcher.launchOk = false
            understood(Command.SetVolume(20), Command.LaunchApp(KnownApp.NETFLIX), Command.Media(MediaAction.PLAY))
            val feedback = handle("son 20, netflix, lecture")
            log.calls shouldContainExactly listOf("volume:20", "launch:NETFLIX")
            feedback.success shouldBe false
            feedback.executed shouldContainExactly listOf(Command.SetVolume(20))
            feedback.message shouldBe "Volume 20 %. Échec de l'action : lancement de Netflix."
        }

    @Test
    fun `failure on the first command gives only the error`() =
        runTest {
            volume.ok = false
            understood(Command.SetVolume(10))
            handle("son 10").message shouldBe "Échec de l'action : volume."
        }

    @Test
    fun `adapter exceptions become business failures`() =
        runTest {
            val crashingMedia =
                object : dev.vizyovoice.domain.port.outbound.MediaPort {
                    override suspend fun send(action: MediaAction): Boolean = error("boom")

                    override suspend fun seekTo(positionMillis: Long): Boolean = error("boom")

                    override suspend fun seekBy(deltaMillis: Long): Boolean = error("boom")
                }
            val executor = CommandExecutor(volume, launcher, crashingMedia, timer, storage, validator, FakeVideoFinder())
            val service = HandleUtteranceService(interpreter, available, CommandPipeline(storage, validator, executor, hub))
            understood(Command.Media(MediaAction.PLAY))
            service("lecture").error shouldBe DomainError.ExecutionFailed("lecture")
        }

    @Test
    fun `blank, too long, not understood and unavailable utterances give clear messages`() =
        runTest {
            handle("   ").error shouldBe DomainError.EmptyUtterance
            handle("a".repeat(301)).error shouldBe DomainError.UtteranceTooLong
            interpreter.answer = Interpretation.NotUnderstood()
            handle("quelle heure est-il").message shouldBe "Je n'ai pas compris la demande."
            interpreter.answer = Interpretation.Unavailable("timeout")
            val unavailable = handle("pause")
            unavailable.error shouldBe DomainError.AssistantUnavailable
            unavailable.offline shouldBe true
            interpreter.calls shouldBe 2
        }

    @Test
    fun `search, timer, message and the Netflix search fallback`() =
        runTest {
            understood(Command.Search(KnownApp.YOUTUBE, " lofi "), Command.SleepTimer(30), Command.ShowMessage("Bonne nuit"))
            handle("cherche lofi, éteins dans 30 min, dis bonne nuit").message shouldBe
                "Recherche « lofi » sur YouTube, Mise en veille dans 30 min, Bonne nuit"
            log.calls shouldContainExactly listOf("search:YOUTUBE:lofi", "timer:30")

            launcher.searchResult = SearchResult.LAUNCHED_ONLY
            understood(Command.Search(KnownApp.NETFLIX, "dune"))
            handle("cherche dune sur netflix").message shouldBe "Netflix lancé (recherche non disponible)"

            launcher.searchResult = SearchResult.FAILED
            handle("cherche dune sur netflix").error shouldBe DomainError.ExecutionFailed("recherche sur Netflix")
        }

    @Test
    fun `all media actions have a phrase`() =
        runTest {
            understood(*MediaAction.entries.map { Command.Media(it) }.toTypedArray())
            handle("tout").message shouldBe "Lecture, Pause, Avance de 30 s, Retour de 30 s"
        }

    @Test
    fun `fast forward and rewind fall back to media keys when no player accepts a seek`() =
        runTest {
            media.seekOk = false
            understood(Command.Media(MediaAction.SEEK_FWD), Command.Media(MediaAction.SEEK_BACK))

            handle("avance puis recule").message shouldBe "Avance rapide, Retour en arrière"
            log.calls shouldContainExactly listOf("seekBy:30000", "media:SEEK_FWD", "seekBy:-30000", "media:SEEK_BACK")
        }

    @Test
    fun `a macro runs its commands, re-validated against installed apps`() =
        runTest {
            storage.saveMacro(Macro("mode film", listOf(Command.SetVolume(35), Command.LaunchApp(KnownApp.NETFLIX))))
            understood(Command.RunMacro("Mode Film"))
            handle("mode film").message shouldBe "Macro « mode film » : Volume 35 %, Netflix lancé"

            launcher.installed = setOf(KnownApp.YOUTUBE)
            handle("mode film").error shouldBe DomainError.AppNotInstalled(KnownApp.NETFLIX)
        }

    @Test
    fun `a macro failing midway reports the failure`() =
        runTest {
            storage.saveMacro(Macro("soiree", listOf(Command.SetVolume(35), Command.Media(MediaAction.PLAY))))
            media.ok = false
            understood(Command.RunMacro("soiree"))
            val feedback = handle("soirée")
            feedback.error shouldBe DomainError.ExecutionFailed("lecture")
            feedback.message shouldBe "Macro « soiree » : Volume 35 %. Échec de l'action : lecture."
        }

    @Test
    fun `an invalid macro rejects the whole sentence before anything runs`() =
        runTest {
            storage.saveMacro(Macro("mode film", listOf(Command.LaunchApp(KnownApp.NETFLIX))))
            launcher.installed = setOf(KnownApp.YOUTUBE)
            understood(Command.SetVolume(40), Command.RunMacro("mode film"))
            handle("son à 40 et mode film").error shouldBe DomainError.AppNotInstalled(KnownApp.NETFLIX)
            log.calls.shouldBeEmpty()
        }

    @Test
    fun `relative volume fails instead of guessing when the level cannot be read`() =
        runTest {
            val blind =
                object : dev.vizyovoice.domain.port.outbound.VolumePort {
                    var set = false

                    override suspend fun level(): Int = error("audio service down")

                    override suspend fun setLevel(level: Int): Boolean {
                        set = true
                        return true
                    }
                }
            val executor = CommandExecutor(blind, launcher, media, timer, storage, validator, FakeVideoFinder())
            val service = HandleUtteranceService(interpreter, available, CommandPipeline(storage, validator, executor, hub))
            understood(Command.AdjustVolume(10))
            service("plus fort").error shouldBe DomainError.ExecutionFailed("volume")
            blind.set shouldBe false
        }

    @Test
    fun `not understood while offline is flagged`() =
        runTest {
            interpreter.answer = Interpretation.NotUnderstood(offline = true)
            val feedback = handle("quelle heure est-il")
            feedback.offline shouldBe true
            feedback.message shouldBe "Je n'ai pas compris la demande. (mode hors ligne)"
        }

    @Test
    fun `a crashing interpreter gives the unavailable message`() =
        runTest {
            val crashing =
                object : dev.vizyovoice.domain.port.outbound.InterpreterPort {
                    override suspend fun interpret(
                        text: String,
                        available: dev.vizyovoice.domain.model.AvailableActions,
                    ): Interpretation = error("bug")
                }
            HandleUtteranceService(crashing, available, pipeline)("pause").error shouldBe DomainError.AssistantUnavailable
        }

    @Test
    fun `direct commands skip the interpreter`() =
        runTest {
            val feedback = execute(Command.Media(MediaAction.PAUSE))
            feedback.message shouldBe "Pause"
            interpreter.calls shouldBe 0
            execute(Command.SetVolume(150)).error shouldBe DomainError.VolumeOutOfRange(150)
        }

    @Test
    fun `every feedback is published to subscribers`() =
        runTest {
            hub.feedback.test {
                execute(Command.Media(MediaAction.PLAY))
                awaitItem().message shouldBe "Lecture"
                execute(Command.SetVolume(-1))
                awaitItem().success shouldBe false
            }
        }

    @Test
    fun `concurrent utterances do not interleave`() =
        runTest {
            understood(Command.AdjustVolume(10), Command.AdjustVolume(10))
            val a = async { handle("plus fort") }
            val b = async { handle("plus fort") }
            a.await()
            b.await()
            volume.current shouldBe 90
            log.calls shouldContainExactly listOf("volume:60", "volume:70", "volume:80", "volume:90")
        }

    @Test
    fun `concurrent macros do not interleave either`() =
        runTest {
            storage.saveMacro(Macro("plus fort", listOf(Command.AdjustVolume(10), Command.AdjustVolume(10))))
            understood(Command.RunMacro("plus fort"))
            val a = async { handle("plus fort") }
            val b = async { execute(Command.RunMacro("plus fort")) }
            a.await()
            b.await()
            volume.current shouldBe 90
            log.calls shouldContainExactly listOf("volume:60", "volume:70", "volume:80", "volume:90")
        }

    @Test
    fun `announcements are shown and said aloud, other actions are only shown`(): Unit =
        runTest {
            understood(Command.Announce("  Le dîner est prêt "))
            handle("dis à tout le monde que le dîner est prêt").message shouldBe "Le dîner est prêt"
            overlay.shown.last() shouldBe "Le dîner est prêt"
            speech.said shouldBe listOf("Le dîner est prêt")

            understood(Command.SetVolume(30))
            handle("mets le son à 30")
            speech.said.size shouldBe 1

            understood(Command.Announce(" "))
            handle("annonce").success shouldBe false
            speech.said.size shouldBe 1
        }
}
