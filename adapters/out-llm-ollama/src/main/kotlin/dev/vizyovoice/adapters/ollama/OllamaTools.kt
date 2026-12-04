package dev.vizyovoice.adapters.ollama

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.Limits
import dev.vizyovoice.domain.model.MediaAction
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonArrayBuilder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * One Ollama tool per [Command] type. The model only *chooses* tools; [toCommand] maps a call back to a
 * command (or null when the call is malformed), and the domain validates it afterwards.
 */
internal object OllamaTools {
    const val SET_VOLUME = "set_volume"
    const val ADJUST_VOLUME = "adjust_volume"
    const val LAUNCH_APP = "launch_app"
    const val SEARCH = "search"
    const val PLAY_VIDEO = "play_video"
    const val MEDIA = "media"
    const val SEEK_TO = "seek_to"
    const val SEEK_BY = "seek_by"
    const val SLEEP_TIMER = "sleep_timer"
    const val SHOW_MESSAGE = "show_message"
    const val RUN_MACRO = "run_macro"

    internal const val FORWARD = "FORWARD"
    internal const val BACK = "BACK"

    fun definitions(available: AvailableActions): JsonArray =
        buildJsonArray {
            volumeTools()
            appTools(available)
            playbackTools()
            otherTools(available)
        }

    private fun JsonArrayBuilder.volumeTools() {
        add(
            tool(
                SET_VOLUME,
                "Règle le volume à un niveau exact, dès que la phrase donne ce niveau après « à » : " +
                    "« mets le son à 40 », « monte le son à 70 » = 70, « baisse le son à 10 » = 10.",
                "level" to intParam("Volume de 0 à 100."),
            ),
        )
        add(
            tool(
                ADJUST_VOLUME,
                "Monte ou baisse le volume d'un écart, sans niveau exact : « monte le son » = +10, " +
                    "« beaucoup » = +20, « monte le son de 50 » = +50, « baisse de 30 » = -30.",
                "delta" to intParam("Écart de -${Limits.MAX_VOLUME_DELTA} à +${Limits.MAX_VOLUME_DELTA}, jamais 0."),
            ),
        )
    }

    private fun JsonArrayBuilder.appTools(available: AvailableActions) {
        val apps = available.installedApps.sortedBy { it.ordinal }.map { it.name }
        if (apps.isNotEmpty()) {
            add(tool(LAUNCH_APP, "Ouvre une application installée.", "app" to enumParam("Application.", apps)))
            add(
                tool(
                    SEARCH,
                    "Ouvre seulement la page de résultats d'une recherche (« cherche … », « recherche … »), sans lancer de vidéo.",
                    "app" to enumParam("Application (YOUTUBE par défaut).", apps),
                    "query" to stringParam("Ce qu'il faut chercher, sans le nom de l'application."),
                ),
            )
        }
        if (KnownApp.YOUTUBE in available.installedApps) {
            add(
                tool(
                    PLAY_VIDEO,
                    "Lance directement la lecture d'une vidéo YouTube (« mets une vidéo de chats », " +
                        "« lance la dernière vidéo de MrBeast »).",
                    "query" to stringParam("Sujet de la vidéo, ou nom de la chaîne quand latest vaut true."),
                    "latest" to boolParam("true pour la dernière vidéo d'une chaîne ou d'un créateur, sinon false."),
                ),
            )
        }
    }

    private fun JsonArrayBuilder.playbackTools() {
        add(
            tool(
                MEDIA,
                "Contrôle la lecture en cours : lecture, pause, ou petit saut en avant ou en arrière " +
                    "quand aucune durée n'est donnée (« avance », « recule »).",
                "action" to enumParam("Action.", MediaAction.entries.map { it.name }),
            ),
        )
        add(
            tool(
                SEEK_TO,
                "Place la vidéo en cours à un moment précis : « mets la vidéo à 10 minutes », " +
                    "« va à 1 heure 20 », « reviens au début » (tout à 0).",
                "hours" to intParam("Heures, 0 si absent."),
                "minutes" to intParam("Minutes, 0 si absent."),
                "seconds" to intParam("Secondes, 0 si absent."),
            ),
        )
        add(
            tool(
                SEEK_BY,
                "Avance ou recule la vidéo en cours d'une durée donnée : « avance de 2 minutes », « recule de 30 secondes ».",
                "direction" to enumParam("FORWARD pour avancer, BACK pour reculer.", listOf(FORWARD, BACK)),
                "minutes" to intParam("Minutes, 0 si absent."),
                "seconds" to intParam("Secondes, 0 si absent."),
            ),
        )
    }

    private fun JsonArrayBuilder.otherTools(available: AvailableActions) {
        add(tool(SLEEP_TIMER, "Éteint l'écran du projecteur après un délai.", "minutes" to intParam("Délai en minutes (1 à 240).")))
        add(
            tool(
                SHOW_MESSAGE,
                "Affiche à l'écran le texte exact que l'utilisateur demande d'afficher (« affiche … », « écris … »). " +
                    "Jamais pour répondre, discuter ou raconter quelque chose.",
                "text" to stringParam("Texte à afficher, recopié de la demande (200 caractères maximum)."),
            ),
        )
        if (available.macroNames.isNotEmpty()) {
            add(tool(RUN_MACRO, "Lance une macro enregistrée.", "name" to enumParam("Nom de la macro.", available.macroNames.sorted())))
        }
    }

    /** Maps one tool call to a command; null when the tool is unknown or its arguments are unusable. */
    fun toCommand(
        name: String,
        args: JsonObject,
    ): Command? = parsers[name]?.invoke(args)

    private val parsers: Map<String, (JsonObject) -> Command?> =
        mapOf(
            SET_VOLUME to { a -> a.int("level")?.let { Command.SetVolume(it) } },
            ADJUST_VOLUME to { a -> a.int("delta")?.let { Command.AdjustVolume(it) } },
            LAUNCH_APP to { a -> a.app("app")?.let { Command.LaunchApp(it) } },
            SEARCH to { a -> a.string("query")?.let { Command.Search(a.app("app") ?: KnownApp.YOUTUBE, it) } },
            PLAY_VIDEO to { a -> a.string("query")?.let { Command.PlayVideo(it, a.bool("latest") ?: false) } },
            MEDIA to { a -> a.mediaAction("action")?.let { Command.Media(it) } },
            SEEK_TO to { a -> a.duration()?.let { Command.SeekTo(it) } },
            SEEK_BY to { a -> a.seekBy() },
            SLEEP_TIMER to { a -> a.int("minutes")?.let { Command.SleepTimer(it) } },
            SHOW_MESSAGE to { a -> a.string("text")?.let { Command.ShowMessage(it) } },
            RUN_MACRO to { a -> a.string("name")?.let { Command.RunMacro(it) } },
        )

    private fun tool(
        name: String,
        description: String,
        vararg params: Pair<String, JsonObject>,
    ): JsonObject =
        buildJsonObject {
            put("type", "function")
            putJsonObject("function") {
                put("name", name)
                put("description", description)
                putJsonObject("parameters") {
                    put("type", "object")
                    putJsonObject("properties") { params.forEach { (key, schema) -> put(key, schema) } }
                    putJsonArray("required") { params.forEach { add(JsonPrimitive(it.first)) } }
                }
            }
        }

    private fun intParam(description: String) =
        buildJsonObject {
            put("type", "integer")
            put("description", description)
        }

    private fun boolParam(description: String) =
        buildJsonObject {
            put("type", "boolean")
            put("description", description)
        }

    private fun stringParam(description: String) =
        buildJsonObject {
            put("type", "string")
            put("description", description)
        }

    private fun enumParam(
        description: String,
        values: List<String>,
    ) = buildJsonObject {
        put("type", "string")
        put("description", description)
        putJsonArray("enum") { values.forEach { add(JsonPrimitive(it)) } }
    }
}
