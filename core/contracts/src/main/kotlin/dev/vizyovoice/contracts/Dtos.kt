package dev.vizyovoice.contracts

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer

@Serializable
enum class AppDto { YOUTUBE, NETFLIX, KODI, SMARTTUBE, ARTE, FRANCE_TV, PLUTO_TV, MOLOTOV, JELLYFIN }

/**
 * A list of apps that skips the ones this version does not know: a projector updated with a new app must not
 * break the status screen of an older phone app.
 */
object KnownAppsSerializer : JsonTransformingSerializer<List<AppDto>>(ListSerializer(AppDto.serializer())) {
    private val names = AppDto.entries.map { it.name }.toSet()

    override fun transformDeserialize(element: JsonElement): JsonElement =
        if (element is JsonArray) JsonArray(element.filter { (it as? JsonPrimitive)?.content in names }) else element
}

/**
 * A list of commands where each one this version cannot read (an app, a topic or a whole command type added by a
 * newer projector) becomes [CommandDto.Unsupported], instead of failing the whole feedback or macro list.
 */
object CommandListSerializer : KSerializer<List<CommandDto>> {
    private val delegate = ListSerializer(CommandDto.serializer())
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(
        encoder: Encoder,
        value: List<CommandDto>,
    ) = delegate.serialize(encoder, value)

    override fun deserialize(decoder: Decoder): List<CommandDto> {
        val json = decoder as? JsonDecoder ?: return delegate.deserialize(decoder)
        val items = json.decodeJsonElement() as? JsonArray ?: throw SerializationException("Expected a list of commands")
        return items.map { item ->
            try {
                json.json.decodeFromJsonElement(CommandDto.serializer(), item)
            } catch (_: SerializationException) {
                CommandDto.Unsupported
            } catch (_: IllegalArgumentException) {
                CommandDto.Unsupported
            }
        }
    }
}

@Serializable
enum class MediaActionDto { PLAY, PAUSE, SEEK_FWD, SEEK_BACK }

@Serializable
enum class InfoTopicDto { NEXT_PRAYER, PRAYER_TIME, PRAYER_TIMES, HIJRI_DATE, IFTAR, SUHOOR, RAMADAN, WEATHER, WEATHER_TOMORROW }

@Serializable
enum class PrayerDto { FAJR, SHURUQ, DHUHR, ASR, MAGHRIB, ISHA }

/** Wire form of a command. Mapped explicitly to the domain by the HTTP adapter. */
@Serializable
sealed interface CommandDto {
    @Serializable
    @SerialName("set_volume")
    data class SetVolume(
        val level: Int,
    ) : CommandDto

    @Serializable
    @SerialName("adjust_volume")
    data class AdjustVolume(
        val delta: Int,
    ) : CommandDto

    @Serializable
    @SerialName("launch_app")
    data class LaunchApp(
        val app: AppDto,
    ) : CommandDto

    @Serializable
    @SerialName("search")
    data class Search(
        val app: AppDto,
        val query: String,
    ) : CommandDto

    /** Plays a YouTube video directly; [latest] = latest upload of the channel named [query]. */
    @Serializable
    @SerialName("play_video")
    data class PlayVideo(
        val query: String,
        val latest: Boolean = false,
    ) : CommandDto

    /** Moves the playing video to [seconds] from its start. */
    @Serializable
    @SerialName("seek_to")
    data class SeekTo(
        val seconds: Int,
    ) : CommandDto

    /** Moves the playing video by [seconds], negative = back. */
    @Serializable
    @SerialName("seek_by")
    data class SeekBy(
        val seconds: Int,
    ) : CommandDto

    @Serializable
    @SerialName("media")
    data class Media(
        val action: MediaActionDto,
    ) : CommandDto

    @Serializable
    @SerialName("sleep_timer")
    data class SleepTimer(
        val minutes: Int,
    ) : CommandDto

    @Serializable
    @SerialName("show_message")
    data class ShowMessage(
        val text: String,
    ) : CommandDto

    @Serializable
    @SerialName("announce")
    data class Announce(
        val text: String,
    ) : CommandDto

    @Serializable
    @SerialName("remind")
    data class Remind(
        val minuteOfDay: Int,
        val text: String,
        val daily: Boolean = false,
    ) : CommandDto

    @Serializable
    @SerialName("recite")
    data class Recite(
        val surah: Int,
        val fromAyah: Int = 1,
    ) : CommandDto

    @Serializable
    @SerialName("find_videos")
    data class FindVideos(
        val query: String,
        val fromChannel: Boolean = false,
    ) : CommandDto

    @Serializable
    @SerialName("pick_video")
    data class PickVideo(
        val number: Int,
    ) : CommandDto

    /** [action]: NEXT_PAGE, PREVIOUS_PAGE, MOST_VIEWED, FIRST_ORDER or CLOSE. */
    @Serializable
    @SerialName("browse_videos")
    data class BrowseVideos(
        val action: String,
    ) : CommandDto

    /** [key]: UP, DOWN, LEFT, RIGHT, OK, BACK or HOME, pressed [times] times. */
    @Serializable
    @SerialName("navigate")
    data class Navigate(
        val key: String,
        val times: Int = 1,
    ) : CommandDto

    /** Clicks what shows [text] on the projector's screen. */
    @Serializable
    @SerialName("click_text")
    data class ClickText(
        val text: String,
    ) : CommandDto

    @Serializable
    @SerialName("run_macro")
    data class RunMacro(
        val name: String,
    ) : CommandDto

    /** Closes network ADB on the projector. */
    @Serializable
    @SerialName("disable_debugging")
    data object DisableDebugging : CommandDto

    /** Opens network ADB for a maintenance window (direct command only). */
    @Serializable
    @SerialName("open_debugging")
    data class OpenDebugging(
        val minutes: Int,
    ) : CommandDto

    /** Answers a question from data (prayer times, Hijri date, Ramadan). */
    @Serializable
    @SerialName("ask")
    data class Ask(
        val question: String,
    ) : CommandDto

    @Serializable
    @SerialName("tell")
    data class Tell(
        val topic: InfoTopicDto,
        val prayer: PrayerDto? = null,
    ) : CommandDto

    /**
     * A command type this client does not know yet (sent by a newer projector). Only produced by
     * [Api.clientJson]; the projector rejects it.
     */
    @Serializable
    @SerialName("unsupported")
    data object Unsupported : CommandDto
}

@Serializable
data class PairRequest(
    val pin: String,
    val deviceName: String = "",
)

@Serializable
data class PairResponse(
    val token: String,
)

@Serializable
data class UtteranceRequest(
    val text: String,
)

@Serializable
data class DisplayMessageRequest(
    val from: String,
    val text: String,
)

@Serializable
data class CommandRequest(
    val command: CommandDto,
)

@Serializable
data class FeedbackDto(
    val success: Boolean,
    val message: String,
    @Serializable(with = CommandListSerializer::class)
    val executed: List<CommandDto> = emptyList(),
    val offline: Boolean = false,
    val errorCode: String? = null,
    val utterance: String? = null,
)

@Serializable
data class StatusDto(
    val version: String,
    val volume: Int,
    @Serializable(with = KnownAppsSerializer::class)
    val installedApps: List<AppDto>,
    val aiOnline: Boolean,
    val debugBridgeOpen: Boolean = false,
)

@Serializable
data class MacroDto(
    val name: String,
    @Serializable(with = CommandListSerializer::class)
    val commands: List<CommandDto>,
)

/**
 * Commands run at a fixed time. [minuteOfDay] is 0..1439 (projector time); [days] holds java.time.DayOfWeek names
 * ("MONDAY"…), empty for every day; [once] for a reminder that runs a single time.
 */
@Serializable
data class RoutineDto(
    val name: String,
    val minuteOfDay: Int,
    @Serializable(with = CommandListSerializer::class)
    val commands: List<CommandDto>,
    val days: List<String> = emptyList(),
    val once: Boolean = false,
    /** ISO date ("2026-12-05") of a reminder set by voice: the only day it runs. */
    val date: String? = null,
)

/** Body of every non-2xx response. [code] is stable (for clients), [message] is French (for humans). */
@Serializable
data class ErrorDto(
    val code: String,
    val message: String,
)

/**
 * Alert at each prayer time: prayer ("FAJR", "SHURUQ", "DHUHR", "ASR", "MAGHRIB", "ISHA") to mode ("OFF", "DISCREET",
 * "FULL"). The hub always answers with every prayer; a phone may send only the ones it changes.
 */
@Serializable
data class PrayerAlertsDto(
    val modes: Map<String, String>,
)

/**
 * Kid mode: [dailyMinutes] of video a day, and only the YouTube [channels] listed (none = every channel).
 * [usedToday] is read-only: the hub ignores it in a PUT.
 */
@Serializable
data class KidModeDto(
    val enabled: Boolean,
    val dailyMinutes: Int,
    val channels: List<String> = emptyList(),
    val usedToday: Int = 0,
)
