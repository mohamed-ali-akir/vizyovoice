package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp

/** "lance YouTube", "ouvre l'appli Netflix", "mets Kodi", "smart tube" → launch an app. */
internal object LaunchAppRule : ClauseRule {
    private val PATTERN =
        Regex("(?:(?:$START|allume|allumer|va sur|aller sur|passe sur) (?:moi )?)?(?:(?:l |une )?(?:appli|application|app) )?(?<app>$APPS)")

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
        val app = match.groups["app"]?.let { appNamed(it.value) } ?: KnownApp.YOUTUBE
        return Command.Search(app, clause.original(query.range))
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
