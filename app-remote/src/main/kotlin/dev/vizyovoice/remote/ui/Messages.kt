package dev.vizyovoice.remote.ui

import android.speech.SpeechRecognizer
import androidx.annotation.StringRes
import dev.vizyovoice.contracts.AppDto
import dev.vizyovoice.contracts.CommandDto
import dev.vizyovoice.contracts.InfoTopicDto
import dev.vizyovoice.contracts.MediaActionDto
import dev.vizyovoice.remote.R
import dev.vizyovoice.remote.data.ApiError
import kotlin.math.abs

/** French message for an API failure. Server messages (already French) win over generic ones. */
fun ApiError.toUiText(): UiText =
    when (this) {
        ApiError.Unreachable -> {
            UiText.Res(R.string.error_unreachable)
        }

        ApiError.NotPaired, ApiError.Unauthorized -> {
            UiText.Res(R.string.error_unauthorized)
        }

        is ApiError.InvalidPin -> {
            message.orRes(R.string.error_invalid_pin)
        }

        is ApiError.PairingConflict -> {
            message.orRes(R.string.error_pairing_conflict)
        }

        is ApiError.Forbidden -> {
            message.orRes(R.string.error_forbidden)
        }

        is ApiError.Rejected -> {
            message.orRes(R.string.error_rejected)
        }

        is ApiError.NotFound -> {
            message.orRes(R.string.error_not_found)
        }

        ApiError.RateLimited -> {
            UiText.Res(R.string.error_rate_limited)
        }

        is ApiError.Unexpected -> {
            if (status == null) UiText.Res(R.string.error_unexpected) else UiText.Res(R.string.error_unexpected_status, listOf(status))
        }
    }

/** Failures worth a "retry" button (transient). */
val ApiError.isRetryable: Boolean
    get() = this == ApiError.Unreachable || this == ApiError.RateLimited || this is ApiError.Unexpected

private fun String?.orRes(
    @StringRes fallback: Int,
): UiText = if (isNullOrBlank()) UiText.Res(fallback) else UiText.Raw(this)

/** Short French description of a command (macro list and editor). */
fun CommandDto.describe(): UiText =
    when (this) {
        is CommandDto.SetVolume -> {
            UiText.Res(R.string.command_set_volume, listOf(level))
        }

        is CommandDto.AdjustVolume -> {
            UiText.Res(if (delta >= 0) R.string.command_volume_up else R.string.command_volume_down, listOf(abs(delta)))
        }

        is CommandDto.LaunchApp -> {
            UiText.Res(R.string.command_launch_app, listOf(app.label()))
        }

        is CommandDto.Search -> {
            UiText.Res(R.string.command_search, listOf(query, app.label()))
        }

        is CommandDto.PlayVideo -> {
            UiText.Res(if (latest) R.string.command_play_latest else R.string.command_play_video, listOf(query))
        }

        is CommandDto.Media -> {
            UiText.Res(action.labelRes())
        }

        is CommandDto.SleepTimer -> {
            UiText.Res(R.string.command_sleep_timer, listOf(minutes))
        }

        is CommandDto.ShowMessage -> {
            UiText.Res(R.string.command_show_message, listOf(text))
        }

        is CommandDto.Announce -> {
            UiText.Res(R.string.command_announce, listOf(text))
        }

        is CommandDto.RunMacro -> {
            UiText.Res(R.string.command_run_macro, listOf(name))
        }

        else -> {
            assistantText()
        }
    }

/** Seeking and the wave 2 assistant commands (security, prayer times, reminders...). */
private fun CommandDto.assistantText(): UiText =
    when (this) {
        is CommandDto.SeekTo -> {
            UiText.Res(R.string.command_seek_to, listOf(clock(seconds)))
        }

        is CommandDto.SeekBy -> {
            seekText(seconds)
        }

        is CommandDto.DisableDebugging -> {
            UiText.Res(R.string.command_disable_debugging)
        }

        is CommandDto.OpenDebugging -> {
            UiText.Res(R.string.command_open_debugging, listOf(minutes))
        }

        is CommandDto.Ask -> {
            UiText.Res(R.string.command_ask, listOf(question))
        }

        is CommandDto.Tell -> {
            UiText.Res(topic.labelRes())
        }

        is CommandDto.Recite -> {
            UiText.Res(R.string.command_recite, listOf(surah))
        }

        is CommandDto.Remind -> {
            UiText.Res(
                if (daily) R.string.command_remind_daily else R.string.command_remind,
                listOf(hourMinute(minuteOfDay), text),
            )
        }

        else -> {
            videoText()
        }
    }

/** The numbered video grid. */
private fun CommandDto.videoText(): UiText =
    when (this) {
        is CommandDto.FindVideos -> {
            UiText.Res(if (fromChannel) R.string.command_find_channel else R.string.command_find_videos, listOf(query))
        }

        is CommandDto.PickVideo -> {
            UiText.Res(R.string.command_pick_video, listOf(number))
        }

        is CommandDto.BrowseVideos -> {
            UiText.Res(R.string.command_browse_videos)
        }

        is CommandDto.Navigate -> {
            UiText.Res(
                if (times >
                    1
                ) {
                    R.string.command_navigate_times
                } else {
                    R.string.command_navigate
                },
                listOf(UiText.Res(keyRes(key)), times),
            )
        }

        is CommandDto.ClickText -> {
            UiText.Res(R.string.command_click_text, listOf(text))
        }

        else -> {
            UiText.Res(R.string.command_unsupported)
        }
    }

@StringRes
private fun keyRes(key: String): Int =
    when (key) {
        "UP" -> R.string.key_up
        "DOWN" -> R.string.key_down
        "LEFT" -> R.string.key_left
        "RIGHT" -> R.string.key_right
        "OK" -> R.string.key_ok
        "BACK" -> R.string.key_back
        "HOME" -> R.string.key_home
        else -> R.string.key_other
    }

fun AppDto.label(): UiText =
    UiText.Res(
        when (this) {
            AppDto.YOUTUBE -> R.string.app_youtube
            AppDto.NETFLIX -> R.string.app_netflix
            AppDto.KODI -> R.string.app_kodi
            AppDto.SMARTTUBE -> R.string.app_smarttube
            AppDto.ARTE -> R.string.app_arte
            AppDto.FRANCE_TV -> R.string.app_france_tv
            AppDto.PLUTO_TV -> R.string.app_pluto_tv
            AppDto.MOLOTOV -> R.string.app_molotov
            AppDto.JELLYFIN -> R.string.app_jellyfin
        },
    )

@StringRes
fun InfoTopicDto.labelRes(): Int =
    when (this) {
        InfoTopicDto.NEXT_PRAYER -> R.string.tell_next_prayer
        InfoTopicDto.PRAYER_TIME -> R.string.tell_prayer_time
        InfoTopicDto.PRAYER_TIMES -> R.string.tell_prayer_times
        InfoTopicDto.HIJRI_DATE -> R.string.tell_hijri_date
        InfoTopicDto.IFTAR -> R.string.tell_iftar
        InfoTopicDto.SUHOOR -> R.string.tell_suhoor
        InfoTopicDto.RAMADAN -> R.string.tell_ramadan
        InfoTopicDto.WEATHER -> R.string.tell_weather
        InfoTopicDto.WEATHER_TOMORROW -> R.string.tell_weather_tomorrow
    }

@StringRes
fun MediaActionDto.labelRes(): Int =
    when (this) {
        MediaActionDto.PLAY -> R.string.media_play
        MediaActionDto.PAUSE -> R.string.media_pause
        MediaActionDto.SEEK_FWD -> R.string.media_seek_fwd
        MediaActionDto.SEEK_BACK -> R.string.media_seek_back
    }

// SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED / ERROR_LANGUAGE_UNAVAILABLE exist from API 31 only.
private const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
private const val ERROR_LANGUAGE_UNAVAILABLE = 13

/**
 * French message for a [SpeechRecognizer] error code, or null when the error needs no message
 * (ERROR_CLIENT is raised when the user stops listening himself).
 */
@StringRes
fun speechErrorMessage(code: Int): Int? =
    when (code) {
        SpeechRecognizer.ERROR_CLIENT -> {
            null
        }

        SpeechRecognizer.ERROR_NO_MATCH -> {
            R.string.speech_error_no_match
        }

        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
            R.string.speech_error_timeout
        }

        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> {
            R.string.speech_error_network
        }

        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
            R.string.speech_error_busy
        }

        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
            R.string.speech_error_permission
        }

        SpeechRecognizer.ERROR_AUDIO -> {
            R.string.speech_error_audio
        }

        ERROR_LANGUAGE_NOT_SUPPORTED, ERROR_LANGUAGE_UNAVAILABLE -> {
            R.string.speech_error_language
        }

        else -> {
            R.string.speech_error_generic
        }
    }

private fun seekText(seconds: Int): UiText =
    UiText.Res(if (seconds >= 0) R.string.command_seek_forward else R.string.command_seek_back, listOf(clock(abs(seconds))))

/** 600 → "10:00", 4830 → "1:20:30". */
internal fun clock(seconds: Int): String {
    val h = seconds / SECONDS_PER_HOUR
    val m = seconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val s = seconds % SECONDS_PER_MINUTE
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3600

/** 1110 → "18 h 30", 420 → "7 h". */
internal fun hourMinute(minuteOfDay: Int): String {
    val hour = minuteOfDay / MINUTES_PER_HOUR
    val minute = minuteOfDay % MINUTES_PER_HOUR
    return if (minute == 0) "$hour h" else "%d h %02d".format(hour, minute)
}

private const val MINUTES_PER_HOUR = 60
