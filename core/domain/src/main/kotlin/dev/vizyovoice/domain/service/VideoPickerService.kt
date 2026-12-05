package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.BrowseAction
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.port.outbound.AppLauncherPort
import dev.vizyovoice.domain.port.outbound.FoundVideo
import dev.vizyovoice.domain.port.outbound.VideoFinderPort
import dev.vizyovoice.domain.port.outbound.VideoGridPort
import dev.vizyovoice.domain.port.outbound.VideoPage
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** How many videos the numbered grid holds right now (0 when none is on screen). */
fun interface VideoGridState {
    suspend fun visibleVideos(): Int

    companion object {
        val NONE = VideoGridState { 0 }
    }
}

/**
 * The numbered video grid: "cherche…" or "montre la chaîne de…" fills it, "mets la 5" plays one, "page suivante",
 * "trie par popularité" and "ferme" move through it. Sorting is done here on the results already fetched.
 */
class VideoPickerService(
    private val finder: VideoFinderPort,
    private val launcher: AppLauncherPort,
    private val grid: VideoGridPort,
) : AssistantActions,
    VideoGridState {
    private val lock = Mutex()
    private var title = ""
    private var found: List<FoundVideo> = emptyList()

    /** Read without the lock by [visibleVideos], which runs before every command. */
    @Volatile
    private var shown: List<FoundVideo> = emptyList()
    private var page = 0
    private var byViews = false

    override suspend fun visibleVideos(): Int {
        val count = shown.size
        return if (count > 0 && safely(false) { grid.isShowing() }) count else 0
    }

    override suspend fun run(command: Command): Outcome<String>? =
        when (command) {
            is Command.FindVideos -> {
                // Fetched outside the lock: a slow search must not hold "pause" or the volume keys.
                val videos = safely(emptyList()) { finder.list(command.query.trim(), command.fromChannel) }
                lock.withLock { find(command, videos) }
            }

            is Command.PickVideo -> {
                lock.withLock { pick(command.number) }
            }

            is Command.BrowseVideos -> {
                lock.withLock { browse(command.action) }
            }

            else -> {
                null
            }
        }

    private suspend fun find(
        command: Command.FindVideos,
        videos: List<FoundVideo>,
    ): Outcome<String> {
        if (videos.isEmpty()) return Outcome.Failure(DomainError.NoVideoFound)
        title = if (command.fromChannel) "Chaîne : ${command.query.trim()}" else "Recherche : ${command.query.trim()}"
        found = videos
        shown = videos
        page = 0
        byViews = false
        if (!display()) return Outcome.Failure(DomainError.ScreenUnavailable)
        return Outcome.Success("${videos.size} vidéos : dites « mets la 1 » à « mets la ${videos.size} »")
    }

    private suspend fun pick(number: Int): Outcome<String> {
        if (shown.isEmpty() || !safely(false) { grid.isShowing() }) return Outcome.Failure(DomainError.NoVideoGrid)
        val video = shown.getOrNull(number - 1) ?: return Outcome.Failure(DomainError.VideoNumberInvalid(number, shown.size))
        if (!safely(false) { launcher.playVideo(KnownApp.YOUTUBE, video.id) }) {
            return Outcome.Failure(DomainError.ExecutionFailed("lecture de la vidéo $number"))
        }
        clear()
        return Outcome.Success("Lecture : ${video.title.take(MAX_TITLE)}")
    }

    private suspend fun browse(action: BrowseAction): Outcome<String> {
        if (shown.isEmpty() || !safely(false) { grid.isShowing() }) return Outcome.Failure(DomainError.NoVideoGrid)
        if (action == BrowseAction.CLOSE) {
            clear()
            return Outcome.Success("Liste fermée")
        }
        return move(action)
    }

    /** Turns the page or reorders the list, then shows it again; at either end, only says so. */
    private suspend fun move(action: BrowseAction): Outcome<String> {
        val pages = pageCount()
        val edge =
            when (action) {
                BrowseAction.NEXT_PAGE -> "Dernière page".takeIf { page + 1 >= pages }
                BrowseAction.PREVIOUS_PAGE -> "Première page".takeIf { page == 0 }
                else -> null
            }
        if (edge != null) return Outcome.Success(edge)
        val before = Triple(shown, page, byViews)
        val phrase =
            when (action) {
                BrowseAction.NEXT_PAGE -> "Page ${++page + 1} sur $pages"
                BrowseAction.PREVIOUS_PAGE -> "Page ${--page + 1} sur $pages"
                BrowseAction.MOST_VIEWED -> reorder(found.sortedByDescending { it.views ?: -1 }, byViews = true, "Les plus vues d'abord")
                else -> reorder(found, byViews = false, "Ordre de YouTube")
            }
        if (!display()) {
            shown = before.first
            page = before.second
            byViews = before.third
            return Outcome.Failure(DomainError.ScreenUnavailable)
        }
        return Outcome.Success(phrase)
    }

    private fun reorder(
        videos: List<FoundVideo>,
        byViews: Boolean,
        phrase: String,
    ): String {
        shown = videos
        page = 0
        this.byViews = byViews
        return phrase
    }

    private suspend fun display(): Boolean {
        val first = page * PAGE_SIZE
        val videos = shown.drop(first).take(PAGE_SIZE).mapIndexed { i, video -> first + i + 1 to video }
        return safely(false) { grid.show(VideoPage(title, videos, page, pageCount(), byViews)) }
    }

    private fun pageCount(): Int = (shown.size + PAGE_SIZE - 1) / PAGE_SIZE

    private suspend fun clear() {
        safely(Unit) { grid.close() }
        found = emptyList()
        shown = emptyList()
        page = 0
    }

    companion object {
        const val PAGE_SIZE = 8
        private const val MAX_TITLE = 80
    }
}
