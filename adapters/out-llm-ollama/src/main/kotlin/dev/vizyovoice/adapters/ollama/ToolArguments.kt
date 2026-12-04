package dev.vizyovoice.adapters.ollama

import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.MediaAction
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** Readers for tool-call arguments. Small models are lenient with types: each reader accepts the usual variants. */

private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3600L

internal fun JsonObject.mediaAction(key: String): MediaAction? =
    string(key)?.uppercase()?.let { name -> MediaAction.entries.firstOrNull { it.name == name } }

internal fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

/** Small models sometimes send numbers as strings ("40"): accept both. */
internal fun JsonObject.int(key: String): Int? {
    val primitive = this[key] as? JsonPrimitive ?: return null
    return primitive.intOrNull ?: primitive.contentOrNull
        ?.trim()
        ?.removeSuffix("%")
        ?.trim()
        ?.toIntOrNull()
}

internal fun JsonObject.bool(key: String): Boolean? {
    val primitive = this[key] as? JsonPrimitive ?: return null
    return primitive.booleanOrNull ?: primitive.contentOrNull
        ?.trim()
        ?.lowercase()
        ?.toBooleanStrictOrNull()
}

/** hours / minutes / seconds, each optional, at least one present; null when out of Int range. */
internal fun JsonObject.duration(): Int? {
    val parts = listOf(int("hours"), int("minutes"), int("seconds"))
    if (parts.all { it == null }) return null
    val (h, m, s) = parts.map { (it ?: 0).toLong() }
    val total = h * SECONDS_PER_HOUR + m * SECONDS_PER_MINUTE + s
    return total.takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt()
}

internal fun JsonObject.seekBy(): Command? {
    val seconds = duration() ?: return null
    return when (string("direction")?.uppercase()) {
        OllamaTools.BACK -> Command.SeekBy(-seconds)
        OllamaTools.FORWARD, null -> Command.SeekBy(seconds)
        else -> null
    }
}

internal fun JsonObject.app(key: String): KnownApp? {
    val raw = string(key)?.uppercase()?.replace(" ", "") ?: return null
    return KnownApp.entries.firstOrNull { it.name == raw }
}
