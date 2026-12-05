package dev.vizyovoice.domain

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.error.errorOrNull
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.Limits
import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.model.Routine
import dev.vizyovoice.domain.service.AssistantActions
import dev.vizyovoice.domain.service.AvailableActionsProvider
import dev.vizyovoice.domain.service.CommandExecutor
import dev.vizyovoice.domain.service.CommandPipeline
import dev.vizyovoice.domain.service.CommandValidator
import dev.vizyovoice.domain.service.ExecuteCommandService
import dev.vizyovoice.domain.service.FeedbackHub
import dev.vizyovoice.domain.service.ManageRoutinesService
import dev.vizyovoice.domain.service.RoutineScheduler
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDateTime

class RoutineTest {
    private val log = DeviceLog()
    private val volume = FakeVolume(current = 50, log = log)
    private val launcher = FakeLauncher(log = log)
    private val storage = InMemoryStorage()
    private val validator = CommandValidator()
    private val overlay = FakeOverlay()
    private val speech = FakeSpeech()
    private val available = AvailableActionsProvider(launcher, storage)
    private var clock = LocalDateTime.of(2026, 12, 4, 12, 0)
    private val routines = ManageRoutinesService(storage, available, validator) { clock }
    private val pipeline =
        CommandPipeline(
            storage,
            validator,
            CommandExecutor(
                volume,
                launcher,
                FakeMedia(log),
                FakeTimer(log),
                storage,
                validator,
                FakeVideoFinder(),
                AssistantActions.of(routines),
            ),
            FeedbackHub(overlay, speech),
        )
    private val scheduler = RoutineScheduler(storage, available, pipeline)
    private val execute = ExecuteCommandService(available, pipeline)

    /** Friday 4 December 2026. */
    private fun at(
        hour: Int,
        minute: Int,
        second: Int = 0,
        day: Int = 4,
    ) = LocalDateTime.of(2026, 12, day, hour, minute, second)

    private fun announce(text: String) = listOf(Command.Announce(text))

    @Test
    fun `a reminder set by voice is said once at its time, then forgotten`(): Unit =
        runBlocking {
            val feedback = execute(Command.Remind(18 * 60 + 30, "Sortir le linge"))
            feedback.success shouldBe true
            feedback.message shouldBe "Rappel à 18 h 30 : Sortir le linge"
            routines.list().single().once shouldBe true

            scheduler.tick(at(18, 29, 10)).shouldBeEmpty()
            scheduler.tick(at(18, 30, 12)) shouldBe listOf("rappel 18 h 30 sortir le linge")
            speech.said.last() shouldBe "Sortir le linge"
            routines.list().shouldBeEmpty()
        }

    @Test
    fun `a daily reminder stays, and every minute is covered once whatever the drift`(): Unit =
        runBlocking {
            execute(Command.Remind(7 * 60, "Médicaments", daily = true)).message shouldBe "Rappel chaque jour à 7 h : Médicaments"
            scheduler.tick(at(6, 59, 59)).shouldBeEmpty()
            scheduler.tick(at(7, 1, 1)).size shouldBe 1
            scheduler.tick(at(7, 2, 0)).shouldBeEmpty()
            scheduler.tick(at(7, 0, 30, day = 5)).size shouldBe 1
            routines.list().size shouldBe 1
        }

    @Test
    fun `days filter the runs, across midnight too`(): Unit =
        runBlocking {
            routines.save(Routine("samedi", 0, announce("Bonne nuit"), days = setOf(DayOfWeek.SATURDAY)))
            routines.save(Routine("vendredi", 23 * 60 + 59, announce("Dodo"), days = setOf(DayOfWeek.FRIDAY)))
            routines.save(Routine("jeudi", 23 * 60 + 59, announce("Non"), days = setOf(DayOfWeek.THURSDAY)))
            scheduler.tick(at(23, 58, 30)).shouldBeEmpty()
            // One tick just after midnight covers Friday 23:59 and Saturday 00:00.
            scheduler.tick(at(0, 0, 30, day = 5)).sorted() shouldBe listOf("samedi", "vendredi")
        }

    @Test
    fun `after a long pause only the last minutes are caught up`(): Unit =
        runBlocking {
            routines.save(Routine("matin", 8 * 60, announce("Bonjour")))
            routines.save(Routine("presque", 11 * 60 + 57, announce("Bientôt midi")))
            scheduler.tick(at(7, 0))
            // Projector asleep from 7 h to 12 h: 8 h is not run at noon, 11 h 57 still is.
            scheduler.tick(at(12, 0, 5)) shouldBe listOf("presque")
        }

    @Test
    fun `the first tick after a start runs a routine of the current minute`(): Unit =
        runBlocking {
            routines.save(Routine("film", 20 * 60 + 30, listOf(Command.SetVolume(35), Command.LaunchApp(KnownApp.NETFLIX))))
            scheduler.tick(at(20, 30, 40)) shouldBe listOf("film")
            log.calls shouldBe listOf("volume:35", "launch:NETFLIX")
        }

    @Test
    fun `a planned macro runs through the usual pipeline`(): Unit =
        runBlocking {
            storage.saveMacro(Macro("mode film", listOf(Command.SetVolume(30))))
            routines.save(Routine("Mode Film ", 21 * 60, listOf(Command.RunMacro("mode film")))).errorOrNull() shouldBe null
            routines.list().single().name shouldBe "mode film"
            scheduler.tick(at(21, 0, 1)) shouldBe listOf("mode film")
            log.calls shouldBe listOf("volume:30")
        }

    @Test
    fun `invalid routines are refused when saved`(): Unit =
        runBlocking {
            val ok = announce("ok")
            routines.save(Routine(" ", 0, ok)).errorOrNull() shouldBe DomainError.RoutineNameInvalid
            routines.save(Routine("x", Limits.MINUTES_PER_DAY, ok)).errorOrNull() shouldBe DomainError.RoutineTimeInvalid(1440)
            routines.save(Routine("x", 0, emptyList())).errorOrNull() shouldBe DomainError.NotUnderstood
            routines.save(Routine("x", 0, listOf(Command.LaunchApp(KnownApp.KODI)))).errorOrNull() shouldBe
                DomainError.AppNotInstalled(KnownApp.KODI)
            routines.save(Routine("x", 0, listOf(Command.RunMacro("inconnue")))).errorOrNull() shouldBe DomainError.UnknownMacro("inconnue")
            routines.save(Routine("x", 0, listOf(Command.Remind(10, "a")))).errorOrNull() shouldBe DomainError.ReminderInRoutine
            routines.save(Routine("x", 0, listOf(Command.OpenDebugging(10)))).errorOrNull() shouldBe DomainError.DirectCommandOnly
            execute(Command.Remind(10, " ")).error shouldBe DomainError.MessageBlank
            execute(Command.Remind(-1, "a")).error shouldBe DomainError.RoutineTimeInvalid(-1)
            routines.list().shouldBeEmpty()
        }

    @Test
    fun `the number of routines is bounded, replacing one is always possible`(): Unit =
        runBlocking {
            repeat(Limits.MAX_ROUTINES) { routines.save(Routine("r$it", it, announce("ok"))) }
            routines.save(Routine("one more", 0, announce("ok"))).errorOrNull() shouldBe DomainError.TooManyRoutines
            routines.save(Routine("r1", 5, announce("changed"))).errorOrNull() shouldBe null
            routines.delete("r1") shouldBe Outcome.Success(Unit)
            routines.delete("r1").errorOrNull() shouldBe DomainError.UnknownRoutine("r1")
        }

    @Test
    fun `a storage failure is a clear error`(): Unit =
        runBlocking {
            storage.failWrites = true
            routines.save(Routine("x", 0, announce("ok"))).errorOrNull() shouldBe DomainError.StorageUnavailable
        }

    @Test
    fun `a reminder for an hour already past is for tomorrow, and a missed one is dropped, never said a day late`(): Unit =
        runBlocking {
            clock = at(19, 0)
            execute(Command.Remind(18 * 60 + 30, "Linge")).message shouldBe "Rappel demain à 18 h 30 : Linge"
            routines.list().single().date shouldBe java.time.LocalDate.of(2026, 12, 5)
            scheduler.tick(at(19, 0, 5)).shouldBeEmpty()

            clock = at(17, 0)
            execute(Command.Remind(18 * 60, "Four")).message shouldBe "Rappel à 18 h : Four"
            // Projector off from 17 h to 20 h: the 18 h reminder is dropped, not kept for tomorrow.
            scheduler.tick(at(20, 0, 1)).shouldBeEmpty()
            routines.list().map { it.name } shouldBe listOf("rappel 18 h 30 linge")
            scheduler.tick(at(18, 30, 2, day = 5)) shouldBe listOf("rappel 18 h 30 linge")
            routines.list().shouldBeEmpty()
        }

    @Test
    fun `the clock going back an hour never runs a routine twice`(): Unit =
        runBlocking {
            routines.save(Routine("nuit", 2 * 60 + 30, announce("Dodo")))
            scheduler.tick(at(2, 29, 30)).shouldBeEmpty()
            scheduler.tick(at(2, 30, 30)) shouldBe listOf("nuit")
            // DST fall-back: 3 h becomes 2 h again.
            scheduler.tick(at(2, 1, 0)).shouldBeEmpty()
            scheduler.tick(at(2, 30, 30)).shouldBeEmpty()
            scheduler.tick(at(2, 31, 30)).shouldBeEmpty()
        }

    @Test
    fun `long reminders at the same time stay distinct`(): Unit =
        runBlocking {
            execute(Command.Remind(8 * 60, "Penser à appeler le plombier pour la cuisine"))
            execute(Command.Remind(8 * 60, "Penser à appeler le plombier pour la salle de bain"))
            routines
                .list()
                .map { it.name }
                .toSet()
                .size shouldBe 2
            routines.list().all { it.name.length <= Limits.MAX_MACRO_NAME_LENGTH } shouldBe true
        }
}
