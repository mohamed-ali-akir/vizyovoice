package dev.vizyovoice.adapters.android

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.port.outbound.AppLauncherPort
import dev.vizyovoice.domain.port.outbound.MediaPort
import dev.vizyovoice.domain.port.outbound.PlaybackStatePort
import dev.vizyovoice.domain.port.outbound.SearchResult
import dev.vizyovoice.domain.port.outbound.VolumePort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Music stream volume through [AudioManager]. */
class AndroidVolume(
    context: Context,
) : VolumePort {
    private val audio = context.getSystemService(AudioManager::class.java)

    override suspend fun level(): Int {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        return VolumeScale.toPercent(audio.getStreamVolume(AudioManager.STREAM_MUSIC), max)
    }

    override suspend fun setLevel(level: Int): Boolean =
        withContext(Dispatchers.Main) {
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val index = VolumeScale.targetIndex(level, audio.getStreamVolume(AudioManager.STREAM_MUSIC), max)
            // FLAG_SHOW_UI: the projector shows its own volume bar, as with the remote.
            runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, index, AudioManager.FLAG_SHOW_UI) }
                .isSuccess
        }
}

/** Launches whitelisted apps by package; YouTube search through its deep link. */
class AndroidAppLauncher(
    private val context: Context,
) : AppLauncherPort {
    private val packages = context.packageManager

    override suspend fun installedApps(): Set<KnownApp> = KnownApp.entries.filter { packageFor(it) != null }.toSet()

    override suspend fun launch(app: KnownApp): Boolean {
        val pkg = packageFor(app) ?: return false
        return start(launchIntent(pkg))
    }

    override suspend fun search(
        app: KnownApp,
        query: String,
    ): SearchResult {
        val pkg = packageFor(app) ?: return SearchResult.FAILED
        return when (app) {
            KnownApp.YOUTUBE -> {
                val view = Intent(Intent.ACTION_VIEW, Uri.parse(SearchLinks.youtube(query))).setPackage(pkg)
                if (start(view)) SearchResult.SEARCHED else fallbackLaunch(pkg)
            }

            // No documented search deep link for Netflix, Kodi or SmartTube on TV builds: open the app instead.
            else -> {
                fallbackLaunch(pkg)
            }
        }
    }

    override suspend fun playVideo(
        app: KnownApp,
        videoId: String,
    ): Boolean {
        // Only YouTube has a documented "watch" deep link on TV builds.
        if (app != KnownApp.YOUTUBE) return false
        val link = SearchLinks.youtubeVideo(videoId) ?: return false
        val pkg = packageFor(app) ?: return false
        return start(Intent(Intent.ACTION_VIEW, Uri.parse(link)).setPackage(pkg))
    }

    private fun fallbackLaunch(pkg: String): SearchResult =
        if (start(launchIntent(pkg))) SearchResult.LAUNCHED_ONLY else SearchResult.FAILED

    private fun packageFor(app: KnownApp): String? = KnownPackages.resolve(app) { launchIntent(it) != null }

    private fun launchIntent(pkg: String): Intent? =
        packages.getLeanbackLaunchIntentForPackage(pkg) ?: packages.getLaunchIntentForPackage(pkg)

    private fun start(intent: Intent?): Boolean {
        if (intent == null || !mayStartActivities()) return false
        return try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    /**
     * Since Android 10 an activity start from the background is dropped silently (no exception). The hub runs
     * from a foreground service, which is not enough: it needs the overlay permission or a bound accessibility
     * service, unless its own screen is on top.
     */
    private fun mayStartActivities(): Boolean =
        Settings.canDrawOverlays(context) || SleepAccessibilityService.isConnected || isInForeground()

    private fun isInForeground(): Boolean =
        ActivityManager.RunningAppProcessInfo().also(ActivityManager::getMyMemoryState).importance ==
            ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
}

/** Media keys sent to the active media session (works with YouTube, Netflix, Kodi). */
class AndroidMedia(
    context: Context,
) : MediaPort,
    PlaybackStatePort {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val sessions = PlayerSessions(context)

    override suspend fun isPlaying(): Boolean? = withContext(Dispatchers.Default) { sessions.isPlaying() }

    override suspend fun seekTo(positionMillis: Long): Boolean = withContext(Dispatchers.Default) { sessions.seekTo(positionMillis) }

    override suspend fun seekBy(deltaMillis: Long): Boolean = withContext(Dispatchers.Default) { sessions.seekBy(deltaMillis) }

    override suspend fun send(action: MediaAction): Boolean {
        val code =
            when (action) {
                MediaAction.PLAY -> KeyEvent.KEYCODE_MEDIA_PLAY
                MediaAction.PAUSE -> KeyEvent.KEYCODE_MEDIA_PAUSE
                MediaAction.SEEK_FWD -> KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
                MediaAction.SEEK_BACK -> KeyEvent.KEYCODE_MEDIA_REWIND
            }
        val now = SystemClock.uptimeMillis()
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0))
        return true
    }
}
