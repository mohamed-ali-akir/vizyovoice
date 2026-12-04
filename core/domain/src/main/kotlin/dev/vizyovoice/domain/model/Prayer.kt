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
}
