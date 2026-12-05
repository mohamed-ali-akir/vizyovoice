package dev.vizyovoice.domain

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.BrowseAction
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.port.outbound.FoundVideo
import dev.vizyovoice.domain.service.AvailableActionsProvider
import dev.vizyovoice.domain.service.CommandValidator
import dev.vizyovoice.domain.service.VideoPickerService
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class VideoPickerTest {
    private val log = DeviceLog()
    private val finder = FakeVideoFinder(log = log)
    private val launcher = FakeLauncher(log = log)
    private val grid = FakeVideoGrid()
    private val picker = VideoPickerService(finder, launcher, grid)

    /** 20 videos: v01 … v20, the 7th the most viewed. */
    private val twenty = (1..20).map { FoundVideo("v%02d-video".format(it), "Vidéo $it", views = if (it == 7) 1_000_000 else it.toLong()) }

    private fun numbers() = grid.page?.videos?.map { it.first }

    @Test
    fun `a search fills the grid eight by eight, numbered across pages`(): Unit =
        runBlocking {
            finder.listed = twenty
            picker.run(Command.FindVideos(" couscous ")) shouldBe Outcome.Success("20 vidéos : dites « mets la 1 » à « mets la 20 »")
            log.calls shouldBe listOf("list:couscous:search")
            grid.page?.title shouldBe "Recherche : couscous"
            numbers() shouldBe (1..8).toList()
            grid.page?.pageCount shouldBe 3
            picker.visibleVideos() shouldBe 20

            picker.run(Command.BrowseVideos(BrowseAction.NEXT_PAGE)) shouldBe Outcome.Success("Page 2 sur 3")
            numbers() shouldBe (9..16).toList()
            picker.run(Command.BrowseVideos(BrowseAction.NEXT_PAGE))
            numbers() shouldBe (17..20).toList()
            picker.run(Command.BrowseVideos(BrowseAction.NEXT_PAGE)) shouldBe Outcome.Success("Dernière page")
            picker.run(Command.BrowseVideos(BrowseAction.PREVIOUS_PAGE)) shouldBe Outcome.Success("Page 2 sur 3")
        }

    @Test
    fun `most viewed first, then back to YouTube's order, a pick plays it and closes the grid`(): Unit =
        runBlocking {
            finder.listed = twenty
            picker.run(Command.FindVideos("MrBeast", fromChannel = true))
            grid.page?.title shouldBe "Chaîne : MrBeast"
            picker.run(Command.BrowseVideos(BrowseAction.MOST_VIEWED)) shouldBe Outcome.Success("Les plus vues d'abord")
            grid.page?.videos?.first() shouldBe (1 to twenty[6])
            grid.page?.byViews shouldBe true
            picker.run(Command.BrowseVideos(BrowseAction.FIRST_ORDER))
            grid.page?.videos?.first() shouldBe (1 to twenty[0])

            picker.run(Command.BrowseVideos(BrowseAction.MOST_VIEWED))
            picker.run(Command.PickVideo(1)) shouldBe Outcome.Success("Lecture : Vidéo 7")
            log.calls.last() shouldBe "play:${KnownApp.YOUTUBE}:v07-video"
            grid.page shouldBe null
            picker.visibleVideos() shouldBe 0
        }

    @Test
    fun `no grid, a number past the end, nothing found or a closed grid are clear failures`(): Unit =
        runBlocking {
            picker.run(Command.PickVideo(3)) shouldBe Outcome.Failure(DomainError.NoVideoGrid)
            picker.run(Command.FindVideos("rien")) shouldBe Outcome.Failure(DomainError.NoVideoFound)
            finder.listed = twenty.take(5)
            picker.run(Command.FindVideos("cinq"))
            picker.run(Command.PickVideo(6)) shouldBe Outcome.Failure(DomainError.VideoNumberInvalid(6, 5))
            // Closed by the remote's Back key: "mets la 2" no longer means a video.
            grid.close()
            picker.visibleVideos() shouldBe 0
            picker.run(Command.PickVideo(2)) shouldBe Outcome.Failure(DomainError.NoVideoGrid)
            picker.run(Command.BrowseVideos(BrowseAction.CLOSE)) shouldBe Outcome.Failure(DomainError.NoVideoGrid)
            grid.works = false
            picker.run(Command.FindVideos("cinq")) shouldBe Outcome.Failure(DomainError.ScreenUnavailable)
        }

    @Test
    fun `a page the screen could not show is not counted`(): Unit =
        runBlocking {
            finder.listed = twenty
            picker.run(Command.FindVideos("vingt"))
            grid.works = false
            picker.run(Command.BrowseVideos(BrowseAction.NEXT_PAGE)) shouldBe Outcome.Failure(DomainError.ScreenUnavailable)
            picker.run(Command.BrowseVideos(BrowseAction.MOST_VIEWED)) shouldBe Outcome.Failure(DomainError.ScreenUnavailable)
            grid.works = true
            picker.run(Command.BrowseVideos(BrowseAction.NEXT_PAGE)) shouldBe Outcome.Success("Page 2 sur 3")
            numbers() shouldBe (9..16).toList()
            grid.page?.byViews shouldBe false
        }

    @Test
    fun `the interpreters see how many videos are on screen, the validator bounds the number`(): Unit =
        runBlocking {
            finder.listed = twenty.take(5)
            picker.run(Command.FindVideos("cinq"))
            val available = AvailableActionsProvider(launcher, InMemoryStorage(), picker).current()
            available.gridVideos shouldBe 5
            val validator = CommandValidator()
            validator.validate(Command.PickVideo(5), available) shouldBe Outcome.Success(Command.PickVideo(5))
            validator.validate(Command.PickVideo(6), available) shouldBe Outcome.Failure(DomainError.VideoNumberInvalid(6, 5))
            validator.validate(Command.FindVideos("  "), available) shouldBe Outcome.Failure(DomainError.QueryBlank)
            validator.validate(Command.PickVideo(0), AvailableActions(setOf(KnownApp.YOUTUBE), emptySet())) shouldBe
                Outcome.Failure(DomainError.VideoNumberInvalid(0, 0))
        }
}
