package dev.vizyovoice.domain.model

/** Normalizes what interpreters return before validation, so both interpreters execute the same plan. */
object CommandPlan {
    /**
     * Drops a [Command.LaunchApp] when the same phrase also searches or plays in that app: the search or playback
     * opens the app itself, so launching it first only adds a screen change. Models often add that launch.
     */
    fun withoutRedundantLaunches(commands: List<Command>): List<Command> {
        val opened = commands.mapNotNullTo(mutableSetOf(), ::appOpenedBy)
        return commands.filterNot { it is Command.LaunchApp && it.app in opened }
    }

    private fun appOpenedBy(command: Command): KnownApp? =
        when (command) {
            is Command.Search -> command.app
            is Command.PlayVideo -> KnownApp.YOUTUBE
            else -> null
        }
}
