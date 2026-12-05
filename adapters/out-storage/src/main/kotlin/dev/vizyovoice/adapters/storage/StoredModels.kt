package dev.vizyovoice.adapters.storage

import dev.vizyovoice.domain.model.BrowseAction
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.InfoTopic
import dev.vizyovoice.domain.model.KidMode
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.model.NavKey
import dev.vizyovoice.domain.model.PairedDevice
import dev.vizyovoice.domain.model.Prayer
import dev.vizyovoice.domain.model.Routine
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate

/** Persistence format, private to this adapter (decoupled from both the domain and the wire contracts). */
@Serializable
internal sealed interface StoredCommand {
    @Serializable
    @SerialName("set_volume")
    data class SetVolume(
        val level: Int,
    ) : StoredCommand

    @Serializable
    @SerialName("adjust_volume")
    data class AdjustVolume(
        val delta: Int,
    ) : StoredCommand

    @Serializable
    @SerialName("launch_app")
    data class LaunchApp(
        val app: String,
    ) : StoredCommand

    @Serializable
    @SerialName("search")
    data class Search(
        val app: String,
        val query: String,
    ) : StoredCommand

    @Serializable
    @SerialName("play_video")
    data class PlayVideo(
        val query: String,
        val latest: Boolean = false,
    ) : StoredCommand

    @Serializable
    @SerialName("seek_to")
    data class SeekTo(
        val seconds: Int,
    ) : StoredCommand

    @Serializable
    @SerialName("seek_by")
    data class SeekBy(
        val seconds: Int,
    ) : StoredCommand

    @Serializable
    @SerialName("media")
    data class Media(
        val action: String,
    ) : StoredCommand

    @Serializable
    @SerialName("sleep_timer")
    data class SleepTimer(
        val minutes: Int,
    ) : StoredCommand

    @Serializable
    @SerialName("show_message")
    data class ShowMessage(
        val text: String,
    ) : StoredCommand

    @Serializable
    @SerialName("announce")
    data class Announce(
        val text: String,
    ) : StoredCommand

    @Serializable
    @SerialName("remind")
    data class Remind(
        val minuteOfDay: Int,
        val text: String,
        val daily: Boolean = false,
    ) : StoredCommand

    @Serializable
    @SerialName("ask")
    data class Ask(
        val question: String,
    ) : StoredCommand

    @Serializable
    @SerialName("recite")
    data class Recite(
        val surah: Int,
        val fromAyah: Int = 1,
    ) : StoredCommand

    @Serializable
    @SerialName("find_videos")
    data class FindVideos(
        val query: String,
        val fromChannel: Boolean = false,
    ) : StoredCommand

    @Serializable
    @SerialName("pick_video")
    data class PickVideo(
        val number: Int,
    ) : StoredCommand

    /** [action]: NEXT_PAGE, PREVIOUS_PAGE, MOST_VIEWED, FIRST_ORDER or CLOSE. */
    @Serializable
    @SerialName("browse_videos")
    data class BrowseVideos(
        val action: String,
    ) : StoredCommand

    @Serializable
    @SerialName("navigate")
    data class Navigate(
        val key: String,
        val times: Int = 1,
    ) : StoredCommand

    @Serializable
    @SerialName("click_text")
    data class ClickText(
        val text: String,
    ) : StoredCommand

    @Serializable
    @SerialName("run_macro")
    data class RunMacro(
        val name: String,
    ) : StoredCommand

    @Serializable
    @SerialName("disable_debugging")
    data object DisableDebugging : StoredCommand

    @Serializable
    @SerialName("tell")
    data class Tell(
        val topic: String,
        val prayer: String? = null,
    ) : StoredCommand

    @Serializable
    @SerialName("open_debugging")
    data class OpenDebugging(
        val minutes: Int,
    ) : StoredCommand
}

@Serializable
internal data class StoredMacro(
    val name: String,
    val commands: List<StoredCommand>,
)

@Serializable
internal data class StoredRoutine(
    val name: String,
    val minuteOfDay: Int,
    val commands: List<StoredCommand>,
    /** java.time.DayOfWeek names; empty = every day. */
    val days: List<String> = emptyList(),
    val once: Boolean = false,
    /** ISO date of a voice reminder ("2026-12-05"). */
    val date: String? = null,
)

@Serializable
internal data class StoredDevice(
    val name: String,
    val tokenHash: String,
    val pairedAtMillis: Long,
)

internal fun Command.toStored(): StoredCommand =
    when (this) {
        is Command.SetVolume -> StoredCommand.SetVolume(level)
        is Command.AdjustVolume -> StoredCommand.AdjustVolume(delta)
        is Command.LaunchApp -> StoredCommand.LaunchApp(app.name)
        is Command.Search -> StoredCommand.Search(app.name, query)
        is Command.PlayVideo -> StoredCommand.PlayVideo(query, latestFromChannel)
        is Command.Media -> StoredCommand.Media(action.name)
        is Command.SleepTimer -> StoredCommand.SleepTimer(minutes)
        is Command.ShowMessage -> StoredCommand.ShowMessage(text)
        is Command.Announce -> StoredCommand.Announce(text)
        is Command.Remind -> StoredCommand.Remind(minuteOfDay, text, daily)
        is Command.Recite -> StoredCommand.Recite(surah, fromAyah)
        is Command.Ask -> StoredCommand.Ask(question)
        is Command.FindVideos -> StoredCommand.FindVideos(query, fromChannel)
        is Command.PickVideo -> StoredCommand.PickVideo(number)
        is Command.BrowseVideos -> StoredCommand.BrowseVideos(action.name)
        is Command.Navigate -> StoredCommand.Navigate(key.name, times)
        is Command.ClickText -> StoredCommand.ClickText(text)
        is Command.RunMacro -> StoredCommand.RunMacro(name)
        is Command.SeekTo -> StoredCommand.SeekTo(seconds)
        is Command.SeekBy -> StoredCommand.SeekBy(seconds)
        is Command.DisableDebugging -> StoredCommand.DisableDebugging
        is Command.OpenDebugging -> StoredCommand.OpenDebugging(minutes)
        is Command.Tell -> StoredCommand.Tell(topic.name, prayer?.name)
    }

/** Returns null for entries written by a future version with an unknown app or action. */
internal fun StoredCommand.toDomain(): Command? =
    when (this) {
        is StoredCommand.SetVolume -> Command.SetVolume(level)

        is StoredCommand.AdjustVolume -> Command.AdjustVolume(delta)

        is StoredCommand.LaunchApp -> app.knownApp()?.let { Command.LaunchApp(it) }

        is StoredCommand.Search -> app.knownApp()?.let { Command.Search(it, query) }

        is StoredCommand.PlayVideo -> Command.PlayVideo(query, latest)

        is StoredCommand.Media -> MediaAction.entries.firstOrNull { it.name == action }?.let { Command.Media(it) }

        is StoredCommand.SleepTimer -> Command.SleepTimer(minutes)

        is StoredCommand.ShowMessage -> Command.ShowMessage(text)

        is StoredCommand.Announce -> Command.Announce(text)

        is StoredCommand.Remind -> Command.Remind(minuteOfDay, text, daily)

        is StoredCommand.Recite -> Command.Recite(surah, fromAyah)

        is StoredCommand.Ask -> Command.Ask(question)

        is StoredCommand.FindVideos -> Command.FindVideos(query, fromChannel)

        is StoredCommand.PickVideo -> Command.PickVideo(number)

        // An action this version does not know (stored by a newer one) drops the command, not the macro file.
        is StoredCommand.BrowseVideos -> BrowseAction.entries.firstOrNull { it.name == action }?.let(Command::BrowseVideos)

        is StoredCommand.Navigate -> NavKey.entries.firstOrNull { it.name == key }?.let { Command.Navigate(it, times) }

        is StoredCommand.ClickText -> Command.ClickText(text)

        is StoredCommand.RunMacro -> Command.RunMacro(name)

        is StoredCommand.SeekTo -> Command.SeekTo(seconds)

        is StoredCommand.SeekBy -> Command.SeekBy(seconds)

        is StoredCommand.DisableDebugging -> Command.DisableDebugging

        is StoredCommand.OpenDebugging -> Command.OpenDebugging(minutes)

        is StoredCommand.Tell -> tell()
    }

private fun StoredCommand.Tell.tell(): Command? {
    val info = InfoTopic.entries.firstOrNull { it.name == topic } ?: return null
    val named = prayer?.let { p -> Prayer.entries.firstOrNull { it.name == p } ?: return null }
    return Command.Tell(info, named)
}

private fun String.knownApp(): KnownApp? = KnownApp.entries.firstOrNull { it.name == this }

internal fun Macro.toStored() = StoredMacro(name, commands.map { it.toStored() })

/** A macro with an unreadable command is dropped rather than silently shortened. */
internal fun StoredMacro.toDomain(): Macro? {
    val mapped = commands.map { it.toDomain() }
    return if (mapped.any { it == null }) null else Macro(name, mapped.filterNotNull())
}

internal fun PairedDevice.toStored() = StoredDevice(name, tokenHash, pairedAtMillis)

internal fun StoredDevice.toDomain() = PairedDevice(name, tokenHash, pairedAtMillis)

internal fun Routine.toStored() =
    StoredRoutine(name, minuteOfDay, commands.map { it.toStored() }, days.map { it.name }.sorted(), once, date?.toString())

/** Like a macro, a routine with an unreadable command or day is dropped rather than silently changed. */
internal fun StoredRoutine.toDomain(): Routine? {
    val mapped = commands.map { it.toDomain() }
    val weekDays = days.map { day -> DayOfWeek.entries.firstOrNull { it.name == day } }
    val day = date?.let { runCatching { LocalDate.parse(it) }.getOrNull() ?: return null }
    if (mapped.any { it == null } || weekDays.any { it == null }) return null
    return Routine(name, minuteOfDay, mapped.filterNotNull(), weekDays.filterNotNull().toSet(), once, day)
}

@Serializable
internal data class StoredKidMode(
    val enabled: Boolean = false,
    val dailyMinutes: Int = KidMode.DEFAULT_MINUTES,
    val channels: List<String> = emptyList(),
) {
    fun toDomain() = KidMode(enabled, dailyMinutes, channels)
}

internal fun KidMode.toStored() = StoredKidMode(enabled, dailyMinutes, channels)

/** [date] is ISO (2026-12-05). */
@Serializable
internal data class StoredKidUsage(
    val date: String,
    val minutes: Int,
)
