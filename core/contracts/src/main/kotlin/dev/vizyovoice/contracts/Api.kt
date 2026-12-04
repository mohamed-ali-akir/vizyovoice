package dev.vizyovoice.contracts

import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

/** Wire constants shared by the projector (server) and the phone (client). */
object Api {
    const val DEFAULT_PORT = 8765
    const val SERVICE_TYPE = "_vizyo._tcp."
    const val SERVICE_NAME = "VizyoHub"

    const val PAIR = "/v1/pair"
    const val UTTERANCES = "/v1/utterances"
    const val COMMANDS = "/v1/commands"
    const val STATUS = "/v1/status"
    const val MACROS = "/v1/macros"
    const val EVENTS = "/v1/events"

    /** One JSON configuration for both sides. Commands are polymorphic on the "type" field. */
    val json: Json =
        Json {
            classDiscriminator = "type"
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = false
        }

    /**
     * Phone side: same format, but a command type added by a newer projector decodes as
     * [CommandDto.Unsupported] instead of failing the whole response.
     */
    val clientJson: Json =
        Json(json) {
            serializersModule =
                SerializersModule {
                    polymorphic(CommandDto::class) { defaultDeserializer { CommandDto.Unsupported.serializer() } }
                }
        }
}
