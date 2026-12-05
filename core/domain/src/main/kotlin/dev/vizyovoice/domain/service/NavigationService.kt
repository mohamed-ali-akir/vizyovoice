package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.port.outbound.ClickResult
import dev.vizyovoice.domain.port.outbound.NavigationPort
import dev.vizyovoice.domain.port.outbound.PressResult
import kotlinx.coroutines.delay

/** Moves around any app by voice: the keys of the remote, and a click on what is written on screen. */
class NavigationService(
    private val navigation: NavigationPort,
    private val pauseMillis: Long = PRESS_INTERVAL_MILLIS,
) : AssistantActions {
    override suspend fun run(command: Command): Outcome<String>? =
        when (command) {
            is Command.Navigate -> press(command)
            is Command.ClickText -> click(command.text.trim())
            else -> null
        }

    /** Stops at the first press that does nothing, and says how many really moved. */
    private suspend fun press(command: Command.Navigate): Outcome<String> {
        var done = 0
        while (done < command.times) {
            if (done > 0) delay(pauseMillis)
            when (safely(PressResult.UNAVAILABLE) { navigation.press(command.key) }) {
                PressResult.PRESSED -> done++
                PressResult.NOTHING -> break
                PressResult.UNAVAILABLE -> return Outcome.Failure(DomainError.NavigationUnavailable)
            }
        }
        return when (done) {
            0 -> Outcome.Failure(DomainError.NothingToSelect)
            1 -> Outcome.Success(command.key.label)
            else -> Outcome.Success("${command.key.label} × $done")
        }
    }

    private suspend fun click(text: String): Outcome<String> =
        when (safely(ClickResult.UNAVAILABLE) { navigation.click(text) }) {
            ClickResult.CLICKED -> Outcome.Success("« $text » sélectionné")
            ClickResult.NOT_FOUND -> Outcome.Failure(DomainError.TextNotOnScreen(text))
            ClickResult.REFUSED -> Outcome.Failure(DomainError.ClickRefused(text))
            ClickResult.UNAVAILABLE -> Outcome.Failure(DomainError.NavigationUnavailable)
        }

    private companion object {
        /** A list lays out the next items on the next frame: pressing faster would stop at the visible edge. */
        const val PRESS_INTERVAL_MILLIS = 150L
    }
}
