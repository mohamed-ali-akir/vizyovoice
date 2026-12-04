package dev.vizyovoice.domain.port.outbound

import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.MediaAction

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

interface OverlayPort {
    suspend fun show(text: String)
}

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
