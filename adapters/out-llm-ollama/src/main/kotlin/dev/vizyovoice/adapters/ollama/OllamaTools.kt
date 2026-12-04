package dev.vizyovoice.adapters.ollama

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.Limits
import dev.vizyovoice.domain.model.MediaAction
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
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
    const val SLEEP_TIMER = "sleep_timer"
    const val SHOW_MESSAGE = "show_message"
    const val RUN_MACRO = "run_macro"

    fun definitions(available: AvailableActions): JsonArray {
        val apps = available.installedApps.sortedBy { it.ordinal }.map { it.name }
        return buildJsonArray {
            add(tool(SET_VOLUME, "Règle le volume à une valeur absolue en pourcentage.", "level" to intParam("Volume de 0 à 100.")))
            add(
                tool(
                    ADJUST_VOLUME,
                    "Monte ou baisse le volume. « un peu » = 10, « beaucoup » = 20.",
                    "delta" to intParam("Variation de -${Limits.MAX_VOLUME_DELTA} à +${Limits.MAX_VOLUME_DELTA}, jamais 0."),
                ),
            )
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
            add(
                tool(
                    MEDIA,
                    "Contrôle la lecture en cours : lecture, pause, avance rapide, retour en arrière.",
                    "action" to enumParam("Action.", MediaAction.entries.map { it.name }),
                ),
            )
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
            SLEEP_TIMER to { a -> a.int("minutes")?.let { Command.SleepTimer(it) } },
            SHOW_MESSAGE to { a -> a.string("text")?.let { Command.ShowMessage(it) } },
            RUN_MACRO to { a -> a.string("name")?.let { Command.RunMacro(it) } },
        )

    private fun JsonObject.mediaAction(key: String): MediaAction? =
        string(key)?.uppercase()?.let { a ->
            MediaAction.entries.firstOrNull {
                it.name ==
                    a
            }
        }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    /** Small models sometimes send numbers as strings ("40"): accept both. */
    private fun JsonObject.int(key: String): Int? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        return primitive.intOrNull ?: primitive.contentOrNull
            ?.trim()
            ?.removeSuffix("%")
            ?.trim()
            ?.toIntOrNull()
    }

    private fun JsonObject.bool(key: String): Boolean? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        return primitive.booleanOrNull ?: primitive.contentOrNull
            ?.trim()
            ?.lowercase()
            ?.toBooleanStrictOrNull()
    }

    private fun JsonObject.app(key: String): KnownApp? {
        val raw = string(key)?.uppercase()?.replace(" ", "") ?: return null
        return KnownApp.entries.firstOrNull { it.name == raw }
    }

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
