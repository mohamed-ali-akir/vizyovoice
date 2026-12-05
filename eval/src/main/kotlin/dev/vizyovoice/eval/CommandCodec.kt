package dev.vizyovoice.eval

import dev.vizyovoice.domain.model.BrowseAction
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.InfoTopic
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.model.NavKey
import dev.vizyovoice.domain.model.Prayer

/**
 * Compact text form of commands used by `utterances.csv` and the report:
 * `set_volume:40`, `adjust_volume:+10`, `launch_app:YOUTUBE`, `search:YOUTUBE:lofi hip hop`, `media:PAUSE`,
 * `sleep_timer:30`, `show_message:Bonne nuit`, `run_macro:mode film`. A list is joined by ` | `; `none` is the empty list.
 */
object CommandCodec {
    const val NONE = "none"
    private const val LIST_SEPARATOR = " | "

    fun parseList(text: String): List<Command> =
        if (text.trim() == NONE) emptyList() else text.split(LIST_SEPARATOR).map { parse(it.trim()) }

    fun formatList(commands: List<Command>): String =
        if (commands.isEmpty()) NONE else commands.joinToString(LIST_SEPARATOR, transform = ::format)

    fun parse(text: String): Command {
        val kind = text.substringBefore(':')
        val argument = text.substringAfter(':', missingDelimiterValue = "")
        NO_ARGUMENT[kind]?.let { return it }
        require(argument.isNotEmpty()) { "Missing argument in command '$text'" }
        return when (kind) {
            "set_volume" -> Command.SetVolume(argument.toInt())
            "adjust_volume" -> Command.AdjustVolume(argument.toInt())
            "launch_app" -> Command.LaunchApp(KnownApp.valueOf(argument))
            "search" -> parseSearch(argument)
            "play_video" -> Command.PlayVideo(argument)
            "play_latest" -> Command.PlayVideo(argument, latestFromChannel = true)
            "media" -> Command.Media(MediaAction.valueOf(argument))
            "sleep_timer" -> Command.SleepTimer(argument.toInt())
            "show_message" -> Command.ShowMessage(argument)
            "announce" -> Command.Announce(argument)
            "ask" -> Command.Ask(argument)
            "remind" -> parseRemind(argument)
            "find_videos" -> Command.FindVideos(argument)
            "find_channel" -> Command.FindVideos(argument, fromChannel = true)
            "pick_video" -> Command.PickVideo(argument.toInt())
            "browse_videos" -> Command.BrowseVideos(BrowseAction.valueOf(argument))
            "navigate" -> argument.split(':').let { Command.Navigate(NavKey.valueOf(it[0]), it.getOrElse(1) { "1" }.toInt()) }
            "click" -> Command.ClickText(argument)
            "recite" -> argument.split(':').map(String::toInt).let { Command.Recite(it[0], it.getOrElse(1) { 1 }) }
            "run_macro" -> Command.RunMacro(argument)
            "seek_to" -> Command.SeekTo(argument.toInt())
            "seek_by" -> Command.SeekBy(argument.toInt())
            "open_debugging" -> Command.OpenDebugging(argument.toInt())
            "tell" -> parseTell(argument)
            else -> throw IllegalArgumentException("Unknown command kind '$kind' in '$text'")
        }
    }

    fun format(command: Command): String =
        when (command) {
            is Command.SetVolume -> "set_volume:${command.level}"
            is Command.AdjustVolume -> "adjust_volume:${if (command.delta > 0) "+" else ""}${command.delta}"
            is Command.LaunchApp -> "launch_app:${command.app.name}"
            is Command.Search -> "search:${command.app.name}:${command.query}"
            is Command.PlayVideo -> "${if (command.latestFromChannel) "play_latest" else "play_video"}:${command.query}"
            is Command.Media -> "media:${command.action.name}"
            is Command.SleepTimer -> "sleep_timer:${command.minutes}"
            is Command.ShowMessage -> "show_message:${command.text}"
            is Command.Announce -> "announce:${command.text}"
            is Command.Ask -> "ask:${command.question}"
            is Command.Remind -> formatRemind(command)
            is Command.FindVideos -> "${if (command.fromChannel) "find_channel" else "find_videos"}:${command.query}"
            is Command.PickVideo -> "pick_video:${command.number}"
            is Command.BrowseVideos -> "browse_videos:${command.action.name}"
            is Command.Navigate -> "navigate:${command.key.name}${if (command.times > 1) ":${command.times}" else ""}"
            is Command.ClickText -> "click:${command.text}"
            is Command.Recite -> "recite:${command.surah}${if (command.fromAyah > 1) ":${command.fromAyah}" else ""}"
            is Command.RunMacro -> "run_macro:${command.name}"
            is Command.SeekTo -> "seek_to:${command.seconds}"
            is Command.SeekBy -> "seek_by:${if (command.seconds > 0) "+" else ""}${command.seconds}"
            is Command.DisableDebugging -> "disable_debugging"
            is Command.OpenDebugging -> "open_debugging:${command.minutes}"
            is Command.Tell -> "tell:${command.topic.name}${command.prayer?.let { ":${it.name}" }.orEmpty()}"
        }

    private fun formatRemind(command: Command.Remind): String {
        val daily = if (command.daily) "daily:" else ""
        return "remind:$daily${command.minuteOfDay / MINUTES_PER_HOUR}h${command.minuteOfDay % MINUTES_PER_HOUR}:${command.text}"
    }

    /** "18h30:sortir le linge", "daily:7h0:prière" (minutes without padding). */
    private fun parseRemind(argument: String): Command.Remind {
        val daily = argument.startsWith("daily:")
        val rest = argument.removePrefix("daily:")
        val (hour, minute) = rest.substringBefore(':').split('h').map(String::toInt)
        return Command.Remind(hour * MINUTES_PER_HOUR + minute, rest.substringAfter(':'), daily)
    }

    private const val MINUTES_PER_HOUR = 60

    /** Commands written without any argument ("disable_debugging"). */
    private val NO_ARGUMENT: Map<String, Command> = mapOf("disable_debugging" to Command.DisableDebugging)

    private fun parseTell(argument: String): Command.Tell =
        Command.Tell(
            InfoTopic.valueOf(argument.substringBefore(':')),
            argument.substringAfter(':', missingDelimiterValue = "").takeIf { it.isNotEmpty() }?.let(Prayer::valueOf),
        )

    private fun parseSearch(argument: String): Command.Search {
        val query = argument.substringAfter(':', missingDelimiterValue = "")
        require(query.isNotEmpty()) { "Missing query in search '$argument'" }
        return Command.Search(KnownApp.valueOf(argument.substringBefore(':')), query)
    }
}
