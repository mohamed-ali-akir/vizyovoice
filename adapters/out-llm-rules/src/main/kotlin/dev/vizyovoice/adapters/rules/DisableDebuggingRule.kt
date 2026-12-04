package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command

/** "coupe le débogage", "désactive l'ADB", "ferme le débogage USB". Turning it back on is never offered by voice. */
internal object DisableDebuggingRule : ClauseRule {
    private const val OFF =
        "(?:coupe|coupes|couper|desactive|desactives|desactiver|ferme|fermes|fermer|arrete|arreter|eteins|eteindre|stoppe)"
    private val PATTERN = Regex("$OFF (?:le |l |la )?(?:mode )?(?:debogage|debug|adb)(?: (?:usb|adb|reseau|wifi|wi fi))?")

    override fun parse(
        clause: Clause,
        available: AvailableActions,
    ): Command? = if (PATTERN.matches(clause.keys)) Command.DisableDebugging else null
}
