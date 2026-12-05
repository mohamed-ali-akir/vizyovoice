package dev.vizyovoice.domain.model

import java.time.LocalDate
import java.time.LocalTime

/** The five daily prayers, plus sunrise (end of the Fajr time), as the mosque publishes them. */
enum class Prayer(
    val label: String,
) {
    FAJR("Fajr"),
    SHURUQ("Chourouq"),
    DHUHR("Dohr"),
    ASR("Asr"),
    MAGHRIB("Maghrib"),
    ISHA("Icha"),
    ;

    companion object {
        val DAILY = listOf(FAJR, DHUHR, ASR, MAGHRIB, ISHA)
    }
}

/** What happens on the projector when a prayer time comes. */
enum class AlertMode {
    /** Nothing. */
    OFF,

    /** A small bubble, no sound, the video goes on (Fajr: the house is asleep). */
    DISCREET,

    /** The video pauses, the prayer's name fills the screen and is said aloud (no adhan, no music). */
    FULL,
}

/** Alert mode for each prayer; a prayer missing from [modes] uses its default. */
data class PrayerAlerts(
    val modes: Map<Prayer, AlertMode> = emptyMap(),
) {
    fun mode(prayer: Prayer): AlertMode = modes[prayer] ?: DEFAULTS.getValue(prayer)

    /** Every prayer with its mode, defaults included, in the day's order. */
    fun all(): Map<Prayer, AlertMode> = Prayer.entries.associateWith(::mode)

    companion object {
        val DEFAULTS: Map<Prayer, AlertMode> =
            Prayer.entries.associateWith {
                when (it) {
                    Prayer.FAJR -> AlertMode.DISCREET
                    Prayer.SHURUQ -> AlertMode.OFF
                    else -> AlertMode.FULL
                }
            }
    }
}

/** One day of the mosque's timetable, in the mosque's time zone. */
data class PrayerDay(
    val date: LocalDate,
    val times: Map<Prayer, LocalTime>,
    /** Friday prayer time, when the mosque publishes one. */
    val jumua: LocalTime? = null,
)

/** What "dis-moi..." questions can ask: answered from data, never by the LLM. */
enum class InfoTopic {
    NEXT_PRAYER,
    PRAYER_TIME,
    PRAYER_TIMES,
    HIJRI_DATE,
    IFTAR,
    SUHOOR,
    RAMADAN,
    WEATHER,
    WEATHER_TOMORROW,
}
