package dev.vizyovoice.domain.port.outbound

import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.model.NavKey
import dev.vizyovoice.domain.model.PrayerDay
import java.time.LocalDate
import java.time.ZoneId

/**
 * Device-side ports. Implementations return false (or [SearchResult.Failed]) instead of throwing
 * when the device refuses an action.
 */
interface VolumePort {
    /** Current music volume in percent (0..100). */
    suspend fun level(): Int

    suspend fun setLevel(level: Int): Boolean
}

interface AppLauncherPort {
    /** Known apps actually installed on the projector (whitelist). */
    suspend fun installedApps(): Set<KnownApp>

    suspend fun launch(app: KnownApp): Boolean

    suspend fun search(
        app: KnownApp,
        query: String,
    ): SearchResult

    /** Opens [app] directly on the video [videoId] (playback starts). */
    suspend fun playVideo(
        app: KnownApp,
        videoId: String,
    ): Boolean
}

enum class SearchResult {
    /** The app opened directly on the search results. */
    SEARCHED,

    /** No search deep link: the app was only launched. */
    LAUNCHED_ONLY,
    FAILED,
}

interface MediaPort {
    suspend fun send(action: MediaAction): Boolean

    /** Moves the playing media to [positionMillis]; false when no player accepts it. */
    suspend fun seekTo(positionMillis: Long): Boolean

    /** Moves the playing media by [deltaMillis] (negative = back); false when no player accepts it. */
    suspend fun seekBy(deltaMillis: Long): Boolean
}

/**
 * Network ADB of the projector. On this ROM ADB listens on port 5555 without any authorization prompt
 * (`ro.adb.secure=0`): anyone on the Wi-Fi can take control while it is open.
 */
interface DebugBridgePort {
    suspend fun isOpen(): Boolean

    /** True when the hub is allowed to close it (WRITE_SECURE_SETTINGS granted once over ADB). */
    suspend fun canClose(): Boolean

    suspend fun close(): Boolean

    /** Same permission as [close]. */
    suspend fun open(): Boolean
}

/** Timetable of the family's mosque (Mawaqit). */
interface PrayerTimesPort {
    /** Times of [date], or null when the timetable could not be read yet (no network and no cache). */
    suspend fun day(date: LocalDate): PrayerDay?

    /** Time zone of the timetable. */
    suspend fun zone(): ZoneId

    /** Days added to the computed Hijri date to follow the mosque's moon sighting (Mawaqit setting). */
    suspend fun hijriAdjustment(): Int
}

interface OverlayPort {
    suspend fun show(text: String)
}

/** Full-screen display of what a phone sent: a message or a photo, closed by itself after a while. */
interface ScreenPort {
    suspend fun showMessage(
        from: String,
        text: String,
    ): Boolean

    /** Closes what is on screen, if anything ("reprends" after a prayer alert). */
    suspend fun dismiss()

    /** A prayer's name full screen ([title]), with [detail] under it; closed by any key of the remote. */
    suspend fun showPrayer(
        title: String,
        detail: String,
    ): Boolean

    /** [image] is a JPEG, PNG or WebP already checked by the domain. */
    suspend fun showPhoto(
        from: String,
        caption: String?,
        image: ByteArray,
    ): Boolean
}

/**
 * Says a French sentence aloud on the projector. Returns at once: sentences are queued and spoken in order, and
 * one that cannot be spoken (voice server off, no network) is dropped silently, the overlay bubble stays.
 */
interface SpeechPort {
    fun say(text: String)
}

/** The remote, pressed by the voice through the accessibility service, in whatever app is in front. */
interface NavigationPort {
    suspend fun press(key: NavKey): PressResult

    /** Clicks the visible element whose text or description matches [text]. */
    suspend fun click(text: String): ClickResult
}

enum class PressResult {
    PRESSED,

    /** Nothing focused could move that way or be validated (edge of a list, app without accessibility nodes). */
    NOTHING,

    /** The accessibility service is off. */
    UNAVAILABLE,
}

enum class ClickResult { CLICKED, NOT_FOUND, REFUSED, UNAVAILABLE }

interface TimerPort {
    suspend fun schedule(minutes: Int): Boolean
}

interface Clock {
    fun nowMillis(): Long
}

/** Source of secrets, injectable for deterministic tests. */
interface SecretGenerator {
    fun pin(length: Int): String

    fun token(bytes: Int): String
}
