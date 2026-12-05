package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Feedback
import dev.vizyovoice.domain.model.KidMode
import dev.vizyovoice.domain.model.KidModeStatus
import dev.vizyovoice.domain.model.KidUsage
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.port.inbound.ManageKidMode
import dev.vizyovoice.domain.port.outbound.Clock
import dev.vizyovoice.domain.port.outbound.FoundVideo
import dev.vizyovoice.domain.port.outbound.KidModeStorePort
import dev.vizyovoice.domain.port.outbound.MediaPort
import dev.vizyovoice.domain.port.outbound.PlaybackStatePort
import dev.vizyovoice.domain.port.outbound.TimerPort
import dev.vizyovoice.domain.port.outbound.VideoFinderPort
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId

/**
 * Screen time of the children. [tick] runs every minute: a minute counts when something plays (or when the device
 * cannot tell), the warning is said [KidMode.WARNING_MINUTES] before the end, and once the day's minutes are spent
 * the projector goes to sleep through the sleep timer (media paused first), again each time it is turned back on.
 */
class KidModeService(
    private val store: KidModeStorePort,
    private val playback: PlaybackStatePort,
    private val timer: TimerPort,
    private val media: MediaPort,
    private val hub: FeedbackHub,
    private val clock: Clock,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
) : ManageKidMode {
    private val lock = Mutex()
    private var lastCounted: Long? = null
    private var sleepAskedAt: Instant? = null
    private var sleepFailed = false

    /** Last settings read: an unreadable disk must not switch kid mode off (fail closed). */
    @Volatile
    private var known: KidMode? = null

    suspend fun settings(): KidMode = safely<KidMode?>(null) { store.kidMode() }?.also { known = it } ?: known ?: KidMode()

    override suspend fun status(): KidModeStatus = KidModeStatus(settings(), usedOn(now()))

    override suspend fun save(mode: KidMode): Outcome<KidModeStatus> {
        val clean =
            mode.copy(
                channels =
                    mode.channels
                        .map(String::trim)
                        .filter(String::isNotEmpty)
                        .distinctBy(KidMode::channelKey),
            )
        invalid(clean)?.let { return Outcome.Failure(DomainError.KidModeInvalid(it)) }
        return lock.withLock {
            if (safely(false) { store.saveKidMode(clean).let { true } }) {
                Outcome.Success(KidModeStatus(clean, usedOn(now())))
            } else {
                Outcome.Failure(DomainError.StorageUnavailable)
            }
        }
    }

    /** Counts the minute [instant] belongs to; returns the minutes used today, or null when nothing was counted. */
    suspend fun tick(instant: Instant): Int? =
        lock.withLock {
            val mode = settings()
            val minute = instant.epochSecond / SECONDS_PER_MINUTE
            if (!mode.enabled || minute == lastCounted) return@withLock null
            if (safely<Boolean?>(null) { playback.isPlaying() } == false) return@withLock null
            lastCounted = minute
            val used = usedOn(instant) + 1
            safely(Unit) { store.saveKidUsage(KidUsage(instant.atZone(zone()).toLocalDate(), used)) }
            enforce(mode, used, instant)
            used
        }

    private suspend fun enforce(
        mode: KidMode,
        used: Int,
        instant: Instant,
    ) {
        val left = mode.dailyMinutes - used
        if (left == KidMode.WARNING_MINUTES) say("Encore $left minutes d'écran pour aujourd'hui.")
        if (left > 0) return
        // One request per stretch of watching: a new one each minute would push the sleep back forever.
        val asked = sleepAskedAt
        if (asked == null || instant.epochSecond - asked.epochSecond >= SLEEP_RETRY_SECONDS) {
            sleepAskedAt = instant
            sleepFailed = !safely(false) { timer.schedule(1) }
            say(
                if (sleepFailed) {
                    "C'est fini pour aujourd'hui. La veille est impossible (service d'accessibilité coupé) : la vidéo est mise en pause."
                } else {
                    "C'est fini pour aujourd'hui. Le projecteur s'éteint dans une minute."
                },
            )
        }
        // Without the sleep timer, every minute still played is paused again.
        if (sleepFailed) safely(false) { media.send(MediaAction.PAUSE) }
    }

    private suspend fun say(text: String) {
        hub.publish(Feedback(success = true, message = text), spoken = text)
    }

    private fun now(): Instant = Instant.ofEpochMilli(clock.nowMillis())

    private suspend fun usedOn(instant: Instant): Int {
        val today = instant.atZone(zone()).toLocalDate()
        return safely(null) { store.kidUsage() }?.takeIf { it.date == today }?.minutes ?: 0
    }

    private fun invalid(mode: KidMode): String? =
        when {
            mode.dailyMinutes !in KidMode.MINUTES -> {
                "Le temps d'écran va de ${KidMode.MINUTES.first} à ${KidMode.MINUTES.last} minutes par jour."
            }

            mode.channels.size > KidMode.MAX_CHANNELS -> {
                "${KidMode.MAX_CHANNELS} chaînes au plus."
            }

            mode.channels.any { it.length > KidMode.MAX_CHANNEL_LENGTH || KidMode.channelKey(it).isEmpty() } -> {
                "Un nom de chaîne fait de 1 à ${KidMode.MAX_CHANNEL_LENGTH} caractères."
            }

            else -> {
                null
            }
        }

    private companion object {
        const val SECONDS_PER_MINUTE = 60L

        /** After the sleep request, the projector is off a minute later; still playing 2 minutes later = turned on again. */
        const val SLEEP_RETRY_SECONDS = 2 * 60L
    }
}

/**
 * Voice searches in kid mode: only videos of the channels the parents chose. Wraps the real finder; with kid mode
 * off, or no channel chosen, it changes nothing.
 */
class KidSafeFinder(
    private val finder: VideoFinderPort,
    private val settings: suspend () -> KidMode,
) : VideoFinderPort {
    override suspend fun find(
        query: String,
        latestFromChannel: Boolean,
    ): FoundVideo? {
        val mode = settings()
        if (!mode.filtersChannels) return finder.find(query, latestFromChannel)
        return finder.list(query, latestFromChannel).firstOrNull { mode.allows(it.channel) }
    }

    override suspend fun allowsOpenSearch(): Boolean = !settings().filtersChannels

    override suspend fun list(
        query: String,
        fromChannel: Boolean,
    ): List<FoundVideo> {
        val mode = settings()
        return finder.list(query, fromChannel).filter { mode.allows(it.channel) }
    }
}
