package dev.vizyovoice.contracts

import kotlinx.serialization.json.Json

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
}
