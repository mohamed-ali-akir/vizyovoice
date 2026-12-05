package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.InfoTopic
import dev.vizyovoice.domain.model.Prayer
import dev.vizyovoice.domain.model.PrayerDay
import dev.vizyovoice.domain.port.outbound.Clock
import dev.vizyovoice.domain.port.outbound.PrayerTimesPort
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.chrono.HijrahChronology
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit

/** A prayer at a precise moment, in the timetable's zone. */
data class PrayerMoment(
    val prayer: Prayer,
    val at: ZonedDateTime,
)

/**
 * Today's and tomorrow's timetables seen from [now]. Times become [ZonedDateTime] so that durations stay right
 * across a daylight-saving change (the night of the last Sunday of March or October).
 */
private class Snapshot(
    val now: ZonedDateTime,
    val today: PrayerDay?,
    val tomorrow: PrayerDay?,
) {
    fun today(prayer: Prayer): ZonedDateTime? = at(today, prayer)

    fun tomorrow(prayer: Prayer): ZonedDateTime? = at(tomorrow, prayer)

    fun next(): PrayerMoment? =
        Prayer.DAILY
            .mapNotNull { prayer -> today(prayer)?.let { PrayerMoment(prayer, it) } }
            .firstOrNull { it.at.isAfter(now) }
            ?: tomorrow(Prayer.FAJR)?.let { PrayerMoment(Prayer.FAJR, it) }

    fun nextPhrase(): String {
        val next = next() ?: return "Horaire de la prochaine prière inconnu"
        val jumua = if (next.at.toLocalDate() == today?.date) jumua(today, next.prayer) else ""
        return "Prochaine prière : ${next.prayer.label} à ${hm(next.at)}, ${until(now, next.at)}$jumua"
    }

    fun prayerPhrase(prayer: Prayer): String {
        val at = today(prayer) ?: return "Horaire de ${prayer.label} inconnu"
        val jumua = jumua(today, prayer)
        if (at.isAfter(now)) return "${prayer.label} à ${hm(at)}, ${until(now, at)}$jumua"
        val again = tomorrow(prayer)?.let { " ; demain à ${hm(it)}${jumua(tomorrow, prayer)}" }.orEmpty()
        return "${prayer.label} était à ${hm(at)}$jumua$again"
    }

    fun suhoorPhrase(): String {
        val end =
            today(Prayer.FAJR)?.takeIf { it.isAfter(now) }
                ?: tomorrow(Prayer.FAJR)
                ?: return "Horaire du Fajr inconnu"
        return "Fin du suhour (Fajr) à ${hm(end)}, ${until(now, end)}"
    }

    /** True once today's Maghrib has passed: the next fast, if any, is tomorrow's. */
    val afterMaghrib: Boolean get() = today(Prayer.MAGHRIB)?.isAfter(now) == false

    private fun at(
        day: PrayerDay?,
        prayer: Prayer,
    ): ZonedDateTime? = day?.times?.get(prayer)?.let { day.date.atTime(it).atZone(now.zone) }
}

/**
 * Answers prayer, Hijri and Ramadan questions from the mosque's timetable. Deterministic and offline once the
 * timetable is cached: the most frequent question of the household must never depend on the LLM or the PC.
 */
class PrayerService(
    private val times: PrayerTimesPort,
    private val clock: Clock,
) : AssistantActions {
    override suspend fun run(command: Command): Outcome<String>? =
        if (command is Command.Tell && command.topic !in WEATHER_TOPICS) answer(command) else null

    private suspend fun answer(command: Command.Tell): Outcome<String> {
        val now = now()
        if (command.topic == InfoTopic.HIJRI_DATE) return Outcome.Success(hijriPhrase(now.toLocalDate()))
        val snapshot = snapshot(now)
        return when {
            command.topic == InfoTopic.RAMADAN -> Outcome.Success(ramadanPhrase(snapshot))
            snapshot.today == null -> Outcome.Failure(DomainError.PrayerTimesUnavailable)
            else -> Outcome.Success(timetablePhrase(command, snapshot, snapshot.today))
        }
    }

    private suspend fun timetablePhrase(
        command: Command.Tell,
        snapshot: Snapshot,
        today: PrayerDay,
    ): String =
        when (command.topic) {
            InfoTopic.NEXT_PRAYER -> {
                snapshot.nextPhrase()
            }

            InfoTopic.PRAYER_TIME -> {
                snapshot.prayerPhrase(command.prayer ?: Prayer.MAGHRIB)
            }

            InfoTopic.PRAYER_TIMES -> {
                "Aujourd'hui : " + Prayer.DAILY.joinToString(", ") { "${it.label} ${hm(today, it)}${jumua(today, it)}" }
            }

            InfoTopic.IFTAR -> {
                iftarPhrase(snapshot)
            }

            else -> {
                snapshot.suhoorPhrase()
            }
        }

    private suspend fun snapshot(now: ZonedDateTime): Snapshot = Snapshot(now, day(now.toLocalDate()), day(now.toLocalDate().plusDays(1)))

    private suspend fun day(date: LocalDate): PrayerDay? = safely<PrayerDay?>(null) { times.day(date) }

    /** Next of the five daily prayers strictly after now (tomorrow's Fajr after Isha). */
    suspend fun nextPrayer(): PrayerMoment? = snapshot(now()).next()

    suspend fun now(): ZonedDateTime {
        val zone = safely(ZoneId.systemDefault()) { times.zone() }
        return Instant.ofEpochMilli(clock.nowMillis()).atZone(zone)
    }

    /** Hijri date of [date], adjusted like the mosque's. */
    suspend fun hijri(date: LocalDate): HijrahDate = HijrahChronology.INSTANCE.date(date).plus(adjustment(), ChronoUnit.DAYS)

    private suspend fun adjustment(): Long = safely(0) { times.hijriAdjustment() }.toLong()

    private suspend fun isRamadan(date: LocalDate): Boolean = hijri(date).get(ChronoField.MONTH_OF_YEAR) == RAMADAN_MONTH

    /**
     * Before Maghrib the iftar is tonight's; after it, the question is about tomorrow's fast. On the eve of
     * Ramadan that is the first iftar, and on its last evening there is no fast tomorrow.
     */
    private suspend fun iftarPhrase(snapshot: Snapshot): String {
        val date = snapshot.now.toLocalDate()
        val ramadanToday = isRamadan(date)
        if (!snapshot.afterMaghrib) {
            val at = snapshot.today(Prayer.MAGHRIB)
            return if (ramadanToday && at != null) "Iftar à ${hm(at)}, ${until(snapshot.now, at)}" else notRamadan(snapshot)
        }
        val tomorrow = snapshot.tomorrow(Prayer.MAGHRIB)?.let(::hm) ?: "?"
        return when {
            !isRamadan(date.plusDays(1)) && ramadanToday -> "Le dernier iftar était ce soir : l'Aïd devrait être demain"
            !isRamadan(date.plusDays(1)) -> notRamadan(snapshot)
            ramadanToday -> "L'iftar était à ${snapshot.today(Prayer.MAGHRIB)?.let(::hm)} ; demain à $tomorrow"
            else -> "Premier iftar demain à $tomorrow"
        }
    }

    private suspend fun notRamadan(snapshot: Snapshot): String = "Pas de Ramadan en ce moment. ${ramadanPhrase(snapshot)}"

    private suspend fun ramadanPhrase(snapshot: Snapshot): String {
        val date = snapshot.now.toLocalDate()
        val hijri = hijri(date)
        if (hijri.get(ChronoField.MONTH_OF_YEAR) == RAMADAN_MONTH) {
            val iftar = snapshot.today(Prayer.MAGHRIB)?.let { ", iftar à ${hm(it)}" }.orEmpty()
            return "Jour ${hijri.get(ChronoField.DAY_OF_MONTH)} du Ramadan$iftar"
        }
        val start = ramadanStart(date, hijri)
        val days = ChronoUnit.DAYS.between(date, start)
        return if (days == 1L) {
            "Le Ramadan devrait commencer demain, ${longDate(start)}"
        } else {
            "Le Ramadan commence dans $days jours, vers le ${longDate(start)}"
        }
    }

    /** First day of the next Ramadan, in the Gregorian calendar, with the mosque's adjustment. */
    private suspend fun ramadanStart(
        today: LocalDate,
        hijri: HijrahDate,
    ): LocalDate {
        val year = hijri.get(ChronoField.YEAR) + if (hijri.get(ChronoField.MONTH_OF_YEAR) > RAMADAN_MONTH) 1 else 0
        val adjustment = adjustment()
        val start = firstOfRamadan(year).minusDays(adjustment)
        return if (start.isBefore(today)) firstOfRamadan(year + 1).minusDays(adjustment) else start
    }

    private fun firstOfRamadan(year: Int): LocalDate = LocalDate.from(HijrahChronology.INSTANCE.date(year, RAMADAN_MONTH, 1))

    private suspend fun hijriPhrase(date: LocalDate): String = "Nous sommes le ${longDate(date)}, ${hijriLabel(date)}"

    /** "24 Joumada al-akhira 1448", adjusted like the mosque's. */
    suspend fun hijriLabel(date: LocalDate): String {
        val hijri = hijri(date)
        val month = HIJRI_MONTHS[hijri.get(ChronoField.MONTH_OF_YEAR) - 1]
        return "${hijri.get(ChronoField.DAY_OF_MONTH)} $month ${hijri.get(ChronoField.YEAR)}"
    }

    private companion object {
        const val RAMADAN_MONTH = 9
        val HIJRI_MONTHS =
            listOf(
                "Mouharram",
                "Safar",
                "Rabi al-awwal",
                "Rabi al-thani",
                "Joumada al-oula",
                "Joumada al-akhira",
                "Rajab",
                "Chaabane",
                "Ramadan",
                "Chawwal",
                "Dhou al-qi'da",
                "Dhou al-hijja",
            )
    }
}

/** Answered by [WeatherService], not from the timetable. */
private val WEATHER_TOPICS = setOf(InfoTopic.WEATHER, InfoTopic.WEATHER_TOMORROW)

private val DAYS = listOf("lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche")
private val MONTHS =
    listOf("janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre")
private const val MINUTES_PER_HOUR = 60

/** On Friday, Dohr is replaced by the Jumua at the mosque's own time: " (Joumoua à 12 h 45)", else "". */
private fun jumua(
    day: PrayerDay?,
    prayer: Prayer,
): String =
    day
        ?.jumua
        ?.takeIf { prayer == Prayer.DHUHR && day.date.dayOfWeek == DayOfWeek.FRIDAY }
        ?.let { " (Joumoua à ${hm(it)})" }
        .orEmpty()

private fun hm(
    day: PrayerDay,
    prayer: Prayer,
): String = day.times[prayer]?.let(::hm) ?: "?"

/** 16:58 → "16 h 58", 6:05 → "6 h 05". */
internal fun hm(time: LocalTime): String = "%d h %02d".format(time.hour, time.minute)

internal fun hm(at: ZonedDateTime): String = hm(at.toLocalTime())

/** "vendredi 4 décembre 2026". */
internal fun longDate(date: LocalDate): String =
    "${DAYS[date.dayOfWeek.value - 1]} ${date.dayOfMonth} ${MONTHS[date.monthValue - 1]} ${date.year}"

/** "dans 42 min", "dans 2 h 05", "maintenant". Minutes are rounded up: never announce a prayer as later than it is. */
internal fun until(
    now: ZonedDateTime,
    at: ZonedDateTime,
): String {
    val seconds = ChronoUnit.SECONDS.between(now, at)
    if (seconds <= 0) return "maintenant"
    val minutes = (seconds + MINUTES_PER_HOUR - 1) / MINUTES_PER_HOUR
    val h = minutes / MINUTES_PER_HOUR
    val m = minutes % MINUTES_PER_HOUR
    return if (h == 0L) "dans $m min" else "dans %d h %02d".format(h, m)
}
