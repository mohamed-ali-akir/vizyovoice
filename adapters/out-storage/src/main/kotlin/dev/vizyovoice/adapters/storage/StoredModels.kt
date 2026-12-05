package dev.vizyovoice.adapters.storage

import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.InfoTopic
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.model.PairedDevice
import dev.vizyovoice.domain.model.Prayer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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
