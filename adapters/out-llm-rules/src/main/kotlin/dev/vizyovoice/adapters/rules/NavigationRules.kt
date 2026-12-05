package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.NavKey

/** "flèche bas", "descends 3 fois", "valide", "retour", "accueil": the keys of the remote, in any app. */
internal object NavigateRule : ClauseRule {
    private const val PRESS_ON = "(?:appuie|appuyer|tape|taper) (?:sur )?(?:(?:la )?touche |(?:le )?bouton )?"
    private const val PRESS = "(?:$PRESS_ON|(?:la )?touche |fais |va |vas )?"
    private const val ARROW = "(?:(?:la )?fleche |vers (?:le |la )?|en |a )?"
    private val KEYS =
        listOf(
            // "descends" alone lowers the volume (AdjustVolumeRule): only "descends 3 fois" reaches this rule.
            Regex("$PRESS${ARROW}bas|descends|descend|plus bas") to NavKey.DOWN,
            Regex("$PRESS${ARROW}haut|remonte|plus haut") to NavKey.UP,
            Regex("$PRESS${ARROW}gauche") to NavKey.LEFT,
            Regex("$PRESS${ARROW}droite") to NavKey.RIGHT,
            // "appuie sur OK", "clique sur OK": "ok" is a filler word, dropped before the rules see the clause.
            Regex(
                "$PRESS(?:valide|valider|validez|entree|confirme|confirmer)|" +
                    "(?:appuie|appuyer|clique|cliquer|clic|tape|taper)(?: sur)?(?: (?:la |le )?(?:touche|bouton))?",
            ) to NavKey.OK,
            // "reviens en arrière" seeks back in the video (SeekRules), before this rule.
            Regex("$PRESS(?:retour|en arriere|precedent)") to NavKey.BACK,
            Regex("$PRESS(?:a )?(?:l )?(?:ecran d )?accueil|menu principal") to NavKey.HOME,
        )

    /** "descends 3 fois", "flèche droite deux fois". */
    private val TIMES = Regex("^(?<key>.+?) (?<n>[0-9]{1,2}) fois$")

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? {
        val counted = TIMES.matchEntire(clause.numeric)
        val keys = counted?.groups?.get("key")?.value ?: clause.numeric
        val times =
            counted
                ?.groups
                ?.get("n")
                ?.value
                ?.toIntOrNull() ?: 1
        val key = KEYS.firstOrNull { (pattern, _) -> pattern.matches(keys) }?.second ?: return null
        return Command.Navigate(key, times)
    }
}

/** "clique sur Profil", "sélectionne Paramètres": what is written on screen, in any app. */
internal object ClickTextRule : ClauseRule {
    private val PATTERN =
        Regex(
            "(?:clique|cliques|cliquer|clic|appuie|appuyer|selectionne|selectionner) " +
                "(?:sur )?(?:(?:le )?bouton |l onglet |le menu |l option )?(?<text>.+)",
        )

    /**
     * Not a label: a lone word left once "ok" is dropped ("clique sur"), or a playback word, which the model reads
     * better as a media command ("appuie sur pause") than a click on a control hidden in full screen.
     */
    private val NOT_A_LABEL = Regex("sur|le|la|les|l|un|une|du|des|ca|ici|pause|play|lecture|lire|stop|reprendre|reprends")

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? {
        val text = PATTERN.matchEntire(clause.keys)?.groups?.get("text") ?: return null
        if (NOT_A_LABEL.matches(text.value)) return null
        return Command.ClickText(clause.original(text.range))
    }
}
