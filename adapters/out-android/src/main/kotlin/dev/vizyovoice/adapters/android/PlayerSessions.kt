package dev.vizyovoice.adapters.android

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.service.notification.NotificationListenerService

/**
 * Declared only so that notification access can be granted to the app: Android then lets it read and drive the
 * media sessions of other apps (YouTube's player). It does not read any notification. See docs/DEVICE.md.
 */
class MediaSessionAccess : NotificationListenerService()

/** Moves the active player through its media session, which YouTube exposes with ACTION_SEEK_TO. */
internal class PlayerSessions(
    context: Context,
) {
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val access = ComponentName(context, MediaSessionAccess::class.java)

    /** False when no session can seek, or when notification access is not granted. */
    fun seekTo(positionMillis: Long): Boolean {
        val player = player() ?: return false
        player.transportControls.seekTo(clamp(player, positionMillis))
        return true
    }

    fun seekBy(deltaMillis: Long): Boolean {
        val player = player() ?: return false
        val position = position(player.playbackState) ?: return false
        player.transportControls.seekTo(clamp(player, position + deltaMillis))
        return true
    }

    /** True when a player session is playing; null without notification access (the state is then unknown). */
    fun isPlaying(): Boolean? =
        try {
            manager.getActiveSessions(access).any { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        } catch (_: SecurityException) {
            null
        }

    /** Most recently active session that is playing or paused and accepts seeks. */
    private fun player(): MediaController? =
        try {
            manager.getActiveSessions(access).firstOrNull { controller ->
                val state = controller.playbackState
                state != null && state.state in USABLE_STATES && state.actions and PlaybackState.ACTION_SEEK_TO != 0L
            }
        } catch (_: SecurityException) {
            // Notification access not granted: the caller falls back to media keys or reports the failure.
            null
        }

    /** Current position, extrapolated from the last update while playing. */
    private fun position(state: PlaybackState?): Long? {
        if (state == null || state.position == PlaybackState.PLAYBACK_POSITION_UNKNOWN) return null
        val elapsed =
            if (state.state == PlaybackState.STATE_PLAYING) {
                ((SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) * state.playbackSpeed).toLong()
            } else {
                0L
            }
        return state.position + elapsed
    }

    /** Stays inside the video: before its last second when the duration is known. */
    private fun clamp(
        player: MediaController,
        positionMillis: Long,
    ): Long {
        val duration = player.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val end = if (duration > END_MARGIN_MILLIS) duration - END_MARGIN_MILLIS else Long.MAX_VALUE
        return positionMillis.coerceIn(0L, end)
    }

    private companion object {
        const val END_MARGIN_MILLIS = 1_000L
        val USABLE_STATES =
            setOf(PlaybackState.STATE_PLAYING, PlaybackState.STATE_PAUSED, PlaybackState.STATE_BUFFERING)
    }
}
