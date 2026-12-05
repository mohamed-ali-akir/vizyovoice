package dev.vizyovoice.domain.model

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Commands run by the projector at a fixed time: a planned macro ("mode film" every Friday at 20 h 30) or a spoken
 * reminder ([Command.Announce]).
 *
 * @property minuteOfDay 0..1439, in the projector's time zone.
 * @property days days it runs on; empty means every day.
 * @property once run at the next occurrence only, then forgotten (a reminder set by voice).
 */
data class Routine(
    val name: String,
    val minuteOfDay: Int,
    val commands: List<Command>,
    val days: Set<DayOfWeek> = emptySet(),
    val once: Boolean = false,
    /** Set on a reminder made by voice: the only date it runs on; missed, it is dropped, never said a day late. */
    val date: LocalDate? = null,
) {
    fun runsOn(day: LocalDate): Boolean = (date == null || date == day) && (days.isEmpty() || day.dayOfWeek in days)

    companion object {
        fun normalizeName(raw: String): String = Macro.normalizeName(raw)
    }
}
