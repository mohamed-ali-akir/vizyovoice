package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.AlertMode
import dev.vizyovoice.domain.model.Feedback
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.model.Prayer
import dev.vizyovoice.domain.model.PrayerAlerts
import dev.vizyovoice.domain.port.inbound.ManagePrayerAlerts
import dev.vizyovoice.domain.port.outbound.MediaPort
import dev.vizyovoice.domain.port.outbound.PrayerTimesPort
import dev.vizyovoice.domain.port.outbound.RecitationPort
import dev.vizyovoice.domain.port.outbound.ScreenPort
import dev.vizyovoice.domain.port.outbound.StoragePort
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * At each prayer time, as set per prayer: a full alert pauses the video (and ends a recitation), shows the prayer's
 * name full screen and says it (voice only: no adhan, no music), "reprends" relaunches the video; a discreet one is a
 * silent bubble. [tick] runs every minute and catches up at most [CATCH_UP_MINUTES] after a pause of the hub.
 */
class PrayerAlertService(
    private val times: PrayerTimesPort,
    private val storage: StoragePort,
    private val media: MediaPort,
    private val recitation: RecitationPort,
    private val screen: ScreenPort,
    private val hub: FeedbackHub,
) : ManagePrayerAlerts {
    private val lock = Mutex()
    private var lastCheck: ZonedDateTime? = null

    /** Prayers already alerted, so that a clock set back never alerts the same prayer twice in a day. */
    private val alerted = mutableSetOf<Pair<LocalDate, Prayer>>()

    override suspend fun alerts(): PrayerAlerts = safely(PrayerAlerts()) { storage.prayerAlerts() }

    override suspend fun save(changes: PrayerAlerts): Outcome<PrayerAlerts> =
        lock.withLock {
            val merged = PrayerAlerts(alerts().modes + changes.modes)
            if (safely(false) { storage.savePrayerAlerts(merged).let { true } }) {
                Outcome.Success(merged)
            } else {
                Outcome.Failure(DomainError.StorageUnavailable)
            }
        }

    /** Alerts for the prayer times passed since the previous call; returns the prayers alerted. */
    suspend fun tick(instant: Instant): List<Prayer> =
        lock.withLock {
            val zone = safely<ZoneId?>(null) { times.zone() } ?: return@withLock emptyList()
            val now = instant.atZone(zone)
            val last = lastCheck
            // The clock went back (time set by hand): start again from here, nothing is replayed.
            if (last != null && now < last) {
                lastCheck = now
                return@withLock emptyList()
            }
            // No timetable yet: the same minutes are tried again at the next tick (within the catch-up).
            val day = safely(null) { times.day(now.toLocalDate()) } ?: return@withLock emptyList()
            lastCheck = now
            val since = maxOf(last ?: now.minusMinutes(1), now.minusMinutes(CATCH_UP_MINUTES))
            val settings = alerts()
            val due =
                day.times
                    .filter { (prayer, time) ->
                        val at = day.date.atTime(time).atZone(zone)
                        at > since && at <= now && settings.mode(prayer) != AlertMode.OFF && (day.date to prayer) !in alerted
                    }.toSortedMap()
            alerted.removeAll { it.first < day.date }
            due.forEach { (prayer, time) ->
                alerted += day.date to prayer
                alert(prayer, time, settings.mode(prayer))
            }
            due.keys.toList()
        }

    private suspend fun alert(
        prayer: Prayer,
        time: LocalTime,
        mode: AlertMode,
    ) {
        val sunrise = prayer == Prayer.SHURUQ
        val name = if (sunrise) "Lever du soleil" else prayer.label
        val message = if (sunrise) "$name (${hm(time)})" else "Heure de la prière : $name (${hm(time)})"
        if (mode == AlertMode.DISCREET) {
            hub.publish(Feedback(success = true, message = message), spoken = null)
            return
        }
        // A recitation plays outside the video's media session: it is ended, not paused.
        safely(false) { recitation.stop() }
        safely(false) { media.send(MediaAction.PAUSE) }
        val shown = safely(false) { screen.showPrayer(name, "${hm(time)} · dites « reprends » pour relancer la vidéo") }
        val spoken = if (sunrise) "Lever du soleil." else "C'est l'heure de la prière. $name."
        hub.publish(Feedback(success = true, message = message), spoken = spoken, bubble = !shown)
    }

    private companion object {
        const val CATCH_UP_MINUTES = 5L
    }
}
