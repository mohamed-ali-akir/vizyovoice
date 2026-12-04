package dev.vizyovoice.domain

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.Feedback
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.port.outbound.FoundVideo
import dev.vizyovoice.domain.port.outbound.Interpretation
import dev.vizyovoice.domain.port.outbound.SearchResult
import dev.vizyovoice.domain.service.AvailableActionsProvider
import dev.vizyovoice.domain.service.CommandExecutor
import dev.vizyovoice.domain.service.CommandPipeline
import dev.vizyovoice.domain.service.CommandValidator
import dev.vizyovoice.domain.service.FeedbackHub
import dev.vizyovoice.domain.service.HandleUtteranceService
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class PlayVideoTest {
    private val log = DeviceLog()
    private val launcher = FakeLauncher(log = log)
    private val finder = FakeVideoFinder(log = log)
    private val storage = InMemoryStorage()
    private val interpreter = FakeInterpreter(Interpretation.NotUnderstood())
    private val validator = CommandValidator()
    private val executor =
        CommandExecutor(FakeVolume(log = log), launcher, FakeMedia(log), FakeTimer(log), storage, validator, finder)
    private val handle =
        HandleUtteranceService(
            interpreter,
            AvailableActionsProvider(launcher, storage),
            CommandPipeline(storage, validator, executor, FeedbackHub(FakeOverlay())),
        )

    private suspend fun play(command: Command): Feedback {
        interpreter.answer = Interpretation.Understood(listOf(command))
        return handle("phrase")
    }

    @Test
    fun `the latest video of a channel is played directly`() =
        runTest {
            finder.found = FoundVideo("dQw4w9WgXcQ", "J'ai survécu 100 jours")

            val feedback = play(Command.PlayVideo("MrBeast", latestFromChannel = true))

            log.calls shouldContainExactly listOf("find:MrBeast:latest", "play:YOUTUBE:dQw4w9WgXcQ")
            feedback.success shouldBe true
            feedback.message shouldBe "Lecture : J'ai survécu 100 jours"
        }

    @Test
    fun `nothing found falls back to the search page`() =
        runTest {
            val feedback = play(Command.PlayVideo("  vidéos de chats  "))

            log.calls shouldContainExactly listOf("find:vidéos de chats:first", "search:YOUTUBE:vidéos de chats")
            feedback.success shouldBe true
            feedback.message shouldBe "Vidéo introuvable, recherche « vidéos de chats » ouverte"
        }

    @Test
    fun `a video that does not open also falls back to the search page`() =
        runTest {
            finder.found = FoundVideo("dQw4w9WgXcQ", "Titre")
            launcher.playOk = false

            play(Command.PlayVideo("chats")).message shouldBe "Vidéo introuvable, recherche « chats » ouverte"
            log.calls shouldContainExactly listOf("find:chats:first", "play:YOUTUBE:dQw4w9WgXcQ", "search:YOUTUBE:chats")
        }

    @Test
    fun `a crashing finder never breaks the command`() =
        runTest {
            finder.crash = true

            play(Command.PlayVideo("chats")).success shouldBe true
            log.calls shouldContainExactly listOf("find:chats:first", "search:YOUTUBE:chats")
        }

    @Test
    fun `fails cleanly when even the search page cannot open`() =
        runTest {
            launcher.searchResult = SearchResult.FAILED

            val feedback = play(Command.PlayVideo("chats"))

            feedback.success shouldBe false
            feedback.error shouldBe DomainError.ExecutionFailed("lecture d'une vidéo YouTube")
        }

    @Test
    fun `long titles are shortened for the overlay`() =
        runTest {
            finder.found = FoundVideo("dQw4w9WgXcQ", "x".repeat(300))

            play(Command.PlayVideo("chats")).message shouldBe "Lecture : " + "x".repeat(80)
        }

    @Test
    fun `needs YouTube installed and a valid query`() =
        runTest {
            val noYoutube = AvailableActions(setOf(KnownApp.NETFLIX), emptySet())
            val withYoutube = AvailableActions(setOf(KnownApp.YOUTUBE), emptySet())

            validator.validate(Command.PlayVideo("chats"), noYoutube) shouldBe
                Outcome.Failure(DomainError.AppNotInstalled(KnownApp.YOUTUBE))
            validator.validate(Command.PlayVideo("  "), withYoutube) shouldBe
                Outcome.Failure(DomainError.QueryBlank)
            validator.validate(Command.PlayVideo("a".repeat(101)), withYoutube).shouldBeInstanceOf<Outcome.Failure>()
            log.calls shouldContainExactly emptyList()
        }
}
