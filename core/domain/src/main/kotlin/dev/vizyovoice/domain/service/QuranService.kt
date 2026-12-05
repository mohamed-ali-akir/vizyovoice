package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.port.outbound.QuranPort
import dev.vizyovoice.domain.port.outbound.RecitationPort

/**
 * "Récite la sourate Yassine": fetches the surah (cached after the first time) and starts the recitation. "Pause" or
 * "stop" said during a recitation ends it instead of pausing the video underneath.
 */
class QuranService(
    private val quran: QuranPort,
    private val recitation: RecitationPort,
) : AssistantActions {
    override suspend fun run(command: Command): Outcome<String>? =
        when {
            command is Command.Recite -> recite(command)
            command is Command.Media && command.action == MediaAction.PAUSE -> stop()
            else -> null
        }

    private suspend fun recite(command: Command.Recite): Outcome<String> {
        val surah = safely(null) { quran.surah(command.surah) } ?: return Outcome.Failure(DomainError.QuranUnavailable)
        if (command.fromAyah > surah.ayahs.size) return Outcome.Failure(DomainError.AyahInvalid(command.fromAyah, surah.ayahs.size))
        if (!safely(false) { recitation.recite(surah, command.fromAyah) }) return Outcome.Failure(DomainError.RecitationUnavailable)
        val from = if (command.fromAyah > 1) ", à partir du verset ${command.fromAyah}" else ""
        return Outcome.Success("Récitation de la sourate ${surah.name} (${surah.number})$from")
    }

    /** Null when nothing was being recited: the pause then goes to the video as usual. */
    private suspend fun stop(): Outcome<String>? = if (safely(false) { recitation.stop() }) Outcome.Success("Récitation arrêtée") else null
}
