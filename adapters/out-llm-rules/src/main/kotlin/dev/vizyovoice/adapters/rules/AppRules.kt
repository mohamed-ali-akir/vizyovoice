package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp

/** "lance YouTube", "ouvre l'appli Netflix", "mets Kodi", "smart tube", "mets la chaîne Arte" → launch an app. */
internal object LaunchAppRule : ClauseRule {
    private val PATTERN =
        Regex(
            "(?:(?:$START|allume|allumer|va sur|aller sur|passe sur) (?:moi )?)?" +
                "(?:(?:l |une )?(?:appli|application|app) |la chaine )?(?<app>$APPS)",
        )

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? =
        PATTERN
            .matchEntire(clause.keys)
            ?.groups
            ?.get("app")
            ?.let { appNamed(it.value) }
            ?.let(Command::LaunchApp)
}

/** "cherche X sur YouTube", "recherche X" (YouTube by default), "cherche X sur Netflix" → search. */
internal object SearchRule : ClauseRule {
    private val VIDEOS_OF = Regex("^(?:des |les )?vid[ée]os (?:de |d'|d’|sur |avec )", RegexOption.IGNORE_CASE)
    private const val SEARCH = "(?:cherche|cherches|chercher|recherche|recherches|rechercher|trouve|trouver|tape)(?: moi)?"

    private val PATTERNS =
        listOf(
            Regex("$SEARCH (?:sur|dans) (?<app>$APPS) (?<query>.+)"),
            Regex("$SEARCH (?<query>.+?)(?: (?:sur|dans) (?<app>$APPS))?"),
        )

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? {
        val match = PATTERNS.firstNotNullOfOrNull { it.matchEntire(clause.keys) } ?: return null
        val query = match.groups["query"] ?: return null
        // No app named: the numbered grid on the projector ("mets la 3"), rather than YouTube's own search page.
        val app = match.groups["app"]?.let { appNamed(it.value) } ?: return Command.FindVideos(videosOf(clause.original(query.range)))
        return Command.Search(app, clause.original(query.range))
    }

    /** "des vidéos de chats" -> "chats": the grid already holds videos. */
    private fun videosOf(query: String): String {
        val trimmed = query.replace(VIDEOS_OF, "")
        return trimmed.ifBlank { query }
    }
}

/**
 * "lance la dernière vidéo de MrBeast" → latest upload of a channel;
 * "mets une vidéo de chats", "joue des vidéos de cuisine sur YouTube" → first matching video.
 */
internal object PlayVideoRule : ClauseRule {
    private const val PLAY = "(?:$START|joue|jouer|passe|passer|montre|montrer)(?: moi)?"
    private const val ON_YOUTUBE = "(?: (?:sur|dans) you ?tube)?"

    private val LATEST = Regex("(?:$PLAY )?(?:la )?(?:derniere|nouvelle) video (?:de |d )(?<query>.+?)$ON_YOUTUBE")
    private val ANY = Regex("$PLAY (?:une|des|un peu de) videos? (?:de |d |sur |avec )?(?<query>.+?)$ON_YOUTUBE")

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? {
        LATEST.matchEntire(clause.keys)?.groups?.get("query")?.let {
            return Command.PlayVideo(clause.original(it.range), latestFromChannel = true)
        }
        return ANY
            .matchEntire(clause.keys)
            ?.groups
            ?.get("query")
            ?.let { Command.PlayVideo(clause.original(it.range)) }
    }
}

/** "affiche bonne nuit à l'écran", "écris coucou" → on-screen message, with the user's own wording. */
internal object ShowMessageRule : ClauseRule {
    private val PATTERN = Regex("(?:affiche|afficher|ecris|ecrire)(?: (?:le )?message)? (?<text>.+?)(?: (?:a|sur) l ecran)?")

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? =
        PATTERN
            .matchEntire(clause.keys)
            ?.groups
            ?.get("text")
            ?.let { Command.ShowMessage(clause.original(it.range)) }
}

/** "dis à tout le monde que le dîner est prêt", "annonce que…", "préviens la famille que…" → said aloud and shown. */
internal object AnnounceRule : ClauseRule {
    private const val EVERYONE = "(?:a )?(?:tout le monde|toute la famille|la famille|tous|toute la maison)"
    private val PATTERN =
        Regex(
            "(?:(?:dis|dites|dire) $EVERYONE|(?:annonce|annoncer)(?: $EVERYONE)?|(?:previens|prevenir) $EVERYONE)" +
                " (?:que |qu )?(?<text>.+)",
        )

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? =
        PATTERN
            .matchEntire(clause.keys)
            ?.groups
            ?.get("text")
            ?.let { Command.Announce(clause.original(it.range)) }
}
