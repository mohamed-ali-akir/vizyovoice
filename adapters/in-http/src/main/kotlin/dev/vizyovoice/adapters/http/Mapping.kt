package dev.vizyovoice.adapters.http

import dev.vizyovoice.contracts.AppDto
import dev.vizyovoice.contracts.CommandDto
import dev.vizyovoice.contracts.FeedbackDto
import dev.vizyovoice.contracts.InfoTopicDto
import dev.vizyovoice.contracts.MacroDto
import dev.vizyovoice.contracts.MediaActionDto
import dev.vizyovoice.contracts.PrayerAlertsDto
import dev.vizyovoice.contracts.PrayerDto
import dev.vizyovoice.contracts.RoutineDto
import dev.vizyovoice.contracts.StatusDto
import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.model.AlertMode
import dev.vizyovoice.domain.model.BrowseAction
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.Feedback
import dev.vizyovoice.domain.model.HubStatus
import dev.vizyovoice.domain.model.InfoTopic
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.model.NavKey
import dev.vizyovoice.domain.model.Prayer
import dev.vizyovoice.domain.model.PrayerAlerts
import dev.vizyovoice.domain.model.Routine
import io.ktor.server.plugins.BadRequestException
import java.time.DayOfWeek
import java.time.LocalDate

/** Explicit wire ↔ domain mapping: the domain never sees a DTO, the wire never sees a domain type. */
internal fun AppDto.toDomain(): KnownApp =
    when (this) {
        AppDto.YOUTUBE -> KnownApp.YOUTUBE
        AppDto.NETFLIX -> KnownApp.NETFLIX
        AppDto.KODI -> KnownApp.KODI
        AppDto.SMARTTUBE -> KnownApp.SMARTTUBE
        AppDto.ARTE -> KnownApp.ARTE
        AppDto.FRANCE_TV -> KnownApp.FRANCE_TV
        AppDto.PLUTO_TV -> KnownApp.PLUTO_TV
        AppDto.MOLOTOV -> KnownApp.MOLOTOV
        AppDto.JELLYFIN -> KnownApp.JELLYFIN
    }

internal fun KnownApp.toDto(): AppDto =
    when (this) {
        KnownApp.YOUTUBE -> AppDto.YOUTUBE
        KnownApp.NETFLIX -> AppDto.NETFLIX
        KnownApp.KODI -> AppDto.KODI
        KnownApp.SMARTTUBE -> AppDto.SMARTTUBE
        KnownApp.ARTE -> AppDto.ARTE
        KnownApp.FRANCE_TV -> AppDto.FRANCE_TV
        KnownApp.PLUTO_TV -> AppDto.PLUTO_TV
        KnownApp.MOLOTOV -> AppDto.MOLOTOV
        KnownApp.JELLYFIN -> AppDto.JELLYFIN
    }

internal fun MediaActionDto.toDomain(): MediaAction =
    when (this) {
        MediaActionDto.PLAY -> MediaAction.PLAY
        MediaActionDto.PAUSE -> MediaAction.PAUSE
        MediaActionDto.SEEK_FWD -> MediaAction.SEEK_FWD
        MediaActionDto.SEEK_BACK -> MediaAction.SEEK_BACK
    }

internal fun MediaAction.toDto(): MediaActionDto =
    when (this) {
        MediaAction.PLAY -> MediaActionDto.PLAY
        MediaAction.PAUSE -> MediaActionDto.PAUSE
        MediaAction.SEEK_FWD -> MediaActionDto.SEEK_FWD
        MediaAction.SEEK_BACK -> MediaActionDto.SEEK_BACK
    }

private fun CommandDto.videoToDomain(): Command =
    when (this) {
        is CommandDto.FindVideos -> Command.FindVideos(query, fromChannel)
        is CommandDto.PickVideo -> Command.PickVideo(number)
        is CommandDto.BrowseVideos -> Command.BrowseVideos(browseAction(action))
        else -> throw BadRequestException("not a video command")
    }

private fun browseAction(name: String): BrowseAction =
    BrowseAction.entries.firstOrNull { it.name == name } ?: throw BadRequestException("unknown action")

private fun CommandDto.playbackToDomain(): Command =
    when (this) {
        is CommandDto.Media -> {
            Command.Media(action.toDomain())
        }

        is CommandDto.SeekTo -> {
            Command.SeekTo(seconds)
        }

        is CommandDto.SeekBy -> {
            Command.SeekBy(seconds)
        }

        is CommandDto.Navigate -> {
            Command.Navigate(
                NavKey.entries.firstOrNull { it.name == key } ?: throw BadRequestException("unknown key"),
                times,
            )
        }

        is CommandDto.ClickText -> {
            Command.ClickText(text)
        }

        else -> {
            throw BadRequestException("not a playback command")
        }
    }

private fun CommandDto.assistantToDomain(): Command =
    when (this) {
        is CommandDto.ShowMessage -> Command.ShowMessage(text)
        is CommandDto.Announce -> Command.Announce(text)
        is CommandDto.Ask -> Command.Ask(question)
        is CommandDto.Remind -> Command.Remind(minuteOfDay, text, daily)
        is CommandDto.Recite -> Command.Recite(surah, fromAyah)
        is CommandDto.Tell -> Command.Tell(InfoTopic.valueOf(topic.name), prayer?.let { Prayer.valueOf(it.name) })
        else -> throw BadRequestException("not an assistant command")
    }

internal fun CommandDto.toDomain(): Command =
    when (this) {
        is CommandDto.Media, is CommandDto.SeekTo, is CommandDto.SeekBy, is CommandDto.Navigate, is CommandDto.ClickText -> {
            playbackToDomain()
        }

        is CommandDto.ShowMessage, is CommandDto.Announce, is CommandDto.Ask,
        is CommandDto.Remind, is CommandDto.Recite, is CommandDto.Tell,
        -> {
            assistantToDomain()
        }

        is CommandDto.SetVolume -> {
            Command.SetVolume(level)
        }

        is CommandDto.AdjustVolume -> {
            Command.AdjustVolume(delta)
        }

        is CommandDto.LaunchApp -> {
            Command.LaunchApp(app.toDomain())
        }

        is CommandDto.Search -> {
            Command.Search(app.toDomain(), query)
        }

        is CommandDto.PlayVideo -> {
            Command.PlayVideo(query, latest)
        }

        is CommandDto.SleepTimer -> {
            Command.SleepTimer(minutes)
        }

        is CommandDto.FindVideos, is CommandDto.PickVideo, is CommandDto.BrowseVideos -> {
            videoToDomain()
        }

        is CommandDto.RunMacro -> {
            Command.RunMacro(name)
        }

        is CommandDto.DisableDebugging -> {
            Command.DisableDebugging
        }

        is CommandDto.OpenDebugging -> {
            Command.OpenDebugging(minutes)
        }

        is CommandDto.Unsupported -> {
            throw BadRequestException("unsupported command")
        }
    }

internal fun Command.toDto(): CommandDto =
    when (this) {
        is Command.SetVolume -> CommandDto.SetVolume(level)
        is Command.AdjustVolume -> CommandDto.AdjustVolume(delta)
        is Command.LaunchApp -> CommandDto.LaunchApp(app.toDto())
        is Command.Search -> CommandDto.Search(app.toDto(), query)
        is Command.PlayVideo -> CommandDto.PlayVideo(query, latestFromChannel)
        is Command.Media -> CommandDto.Media(action.toDto())
        is Command.SleepTimer -> CommandDto.SleepTimer(minutes)
        is Command.ShowMessage -> CommandDto.ShowMessage(text)
        is Command.Announce -> CommandDto.Announce(text)
        is Command.Ask -> CommandDto.Ask(question)
        is Command.Remind -> CommandDto.Remind(minuteOfDay, text, daily)
        is Command.Recite -> CommandDto.Recite(surah, fromAyah)
        is Command.FindVideos -> CommandDto.FindVideos(query, fromChannel)
        is Command.PickVideo -> CommandDto.PickVideo(number)
        is Command.BrowseVideos -> CommandDto.BrowseVideos(action.name)
        is Command.Navigate -> CommandDto.Navigate(key.name, times)
        is Command.ClickText -> CommandDto.ClickText(text)
        is Command.RunMacro -> CommandDto.RunMacro(name)
        is Command.SeekTo -> CommandDto.SeekTo(seconds)
        is Command.SeekBy -> CommandDto.SeekBy(seconds)
        is Command.DisableDebugging -> CommandDto.DisableDebugging
        is Command.OpenDebugging -> CommandDto.OpenDebugging(minutes)
        is Command.Tell -> CommandDto.Tell(InfoTopicDto.valueOf(topic.name), prayer?.let { PrayerDto.valueOf(it.name) })
    }

/** Stable, client-facing code of a business error (class name in snake_case). */
internal fun DomainError.code(): String = (this::class.simpleName ?: "error").replace(Regex("([a-z])([A-Z])"), "$1_$2").lowercase()

internal fun Feedback.toDto(): FeedbackDto =
    FeedbackDto(
        success = success,
        message = message,
        executed = executed.map { it.toDto() },
        offline = offline,
        errorCode = error?.code(),
        utterance = utterance,
    )

internal fun HubStatus.toDto(): StatusDto =
    StatusDto(version, volume, installedApps.map { it.toDto() }.sortedBy { it.ordinal }, aiOnline, debugBridgeOpen)

internal fun Macro.toDto(): MacroDto = MacroDto(name, commands.map { it.toDto() })

internal fun MacroDto.toDomain(): Macro = Macro(name, commands.map { it.toDomain() })

internal fun Routine.toDto(): RoutineDto =
    RoutineDto(name, minuteOfDay, commands.map { it.toDto() }, days.sorted().map { it.name }, once, date?.toString())

/** An unknown day name is the client's mistake: 400, like any unreadable body. */
internal fun RoutineDto.toDomain(): Routine =
    Routine(
        name = name,
        minuteOfDay = minuteOfDay,
        commands = commands.map { it.toDomain() },
        days = days.map { day -> DayOfWeek.entries.firstOrNull { it.name == day } ?: throw BadRequestException("unknown day") }.toSet(),
        once = once,
        date = date?.let { runCatching { LocalDate.parse(it) }.getOrNull() ?: throw BadRequestException("bad date") },
    )

internal fun PrayerAlerts.toDto(): PrayerAlertsDto = PrayerAlertsDto(all().entries.associate { (prayer, mode) -> prayer.name to mode.name })

/** An unknown prayer or mode is a client error (400), never silently dropped. */
internal fun PrayerAlertsDto.toDomain(): PrayerAlerts =
    PrayerAlerts(
        modes.entries.associate { (prayer, mode) ->
            val key = Prayer.entries.firstOrNull { it.name == prayer } ?: throw BadRequestException("unknown prayer")
            key to (AlertMode.entries.firstOrNull { it.name == mode } ?: throw BadRequestException("unknown alert mode"))
        },
    )
