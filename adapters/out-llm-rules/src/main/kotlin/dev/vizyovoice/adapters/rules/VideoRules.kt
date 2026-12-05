package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.BrowseAction
import dev.vizyovoice.domain.model.Command

/** "montre la chaîne de Cuisine Ensemble", "les vidéos de la chaîne MrBeast" → numbered grid of a channel. */
internal object FindChannelRule : ClauseRule {
    private const val SHOW = "(?:montre|montrez|montrer|affiche|afficher|ouvre|va sur|liste)(?: moi| nous)?"
    private val PATTERNS =
        listOf(
            Regex("$SHOW (?:la|les) (?:chaine|videos de la chaine)(?: you ?tube)? (?:de |d )?(?<query>.+)"),
            Regex("(?:$SHOW )?les (?:dernieres )?videos de la chaine(?: you ?tube)? (?:de |d )?(?<query>.+)"),
        )

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? =
        PATTERNS
            .firstNotNullOfOrNull { it.matchEntire(clause.keys) }
            ?.groups
            ?.get("query")
            // "ouvre la chaîne Arte" is the Arte app, not a YouTube channel.
            ?.takeIf { appNamed(it.value) == null }
            ?.let { Command.FindVideos(clause.original(it.range), fromChannel = true) }
}

/** While a grid is on screen: "mets la 5", "la 12", "numéro 3", "lance la vidéo 7" → that video. */
internal object PickVideoRule : ClauseRule {
    private val PATTERN =
        Regex(
            "(?:(?:$PUT|lance|joue|choisis|choisir|prends|prendre|regarde|regarder) )?(?:la |le )?(?:video )?(?:numero |n )?(?<n>\\d{1,2})",
        )

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? {
        if (available.gridVideos == 0) return null
        val number =
            PATTERN
                .matchEntire(clause.numeric)
                ?.groups
                ?.get("n")
                ?.value
                ?.toIntOrNull() ?: return null
        return Command.PickVideo(number)
    }
}

/** While a grid is on screen: "page suivante", "trie par popularité", "ferme la liste"… */
internal object BrowseVideosRule : ClauseRule {
    private const val PAGE = "(?:(?:va a la|passe a la|la) )?page"
    private val ACTIONS =
        listOf(
            Regex("$PAGE (?:suivante|d apres)|suivante?|la suite|plus de videos|d autres videos|encore") to BrowseAction.NEXT_PAGE,
            Regex("$PAGE (?:precedente|d avant)|precedente?|reviens|retourne en arriere") to BrowseAction.PREVIOUS_PAGE,
            Regex(
                "(?:(?:trie|tri|trier|classe|classer|range|ranger|mets|montre)(?: moi)?(?: les)? )?(?:par )?" +
                    "(?:popularite|les plus (?:vues|populaires|regardees)|nombre de vues|par vues)",
            ) to BrowseAction.MOST_VIEWED,
            Regex("(?:(?:trie|remets|mets)(?: les)? )?(?:dans )?l?(?:ordre normal|ordre de (?:depart|youtube)|par pertinence)") to
                BrowseAction.FIRST_ORDER,
            Regex("(?:ferme|fermer|quitte|quitter|cache|cacher|enleve|annule)(?: (?:la|les) (?:liste|videos|grille))?") to
                BrowseAction.CLOSE,
        )

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? {
        if (available.gridVideos == 0) return null
        return ACTIONS.firstOrNull { (pattern, _) -> pattern.matches(clause.keys) }?.let { Command.BrowseVideos(it.second) }
    }
}
