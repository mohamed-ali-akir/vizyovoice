package dev.vizyovoice.adapters.mawaqit

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/**
 * The yearly timetable a mosque publishes on Mawaqit: 12 months, each mapping a day ("1".."31") to
 * [Fajr, Chourouq, Dohr, Asr, Maghrib, Icha] as "HH:mm". The mosque sets these times itself (some are fixed,
 * such as Icha), so they are read, never recomputed.
 */
@Serializable
data class MosqueTimetable(
    val slug: String,
    val name: String,
    val timezone: String,
    val jumua: String? = null,
    val hijriAdjustment: Int = 0,
    val calendar: List<Map<String, List<String>>>,
    val fetchedAtMillis: Long = 0,
)

/** Reads `confData`, the JSON the public mosque page embeds for its own display. */
internal object MawaqitPage {
    private val MARKER = Regex("""confData\s*=\s*\{""")
    private const val MONTHS = 12
    private const val TIMES_PER_DAY = 6
    private const val BACKSLASH = '\\'
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(
        html: String,
        slug: String,
    ): MosqueTimetable? {
        val data = configObject(html) ?: return null
        val calendar = (data["calendar"] as? JsonArray)?.mapNotNull(::month) ?: return null
        if (calendar.size != MONTHS || calendar.any { it.isEmpty() }) return null
        return MosqueTimetable(
            slug = slug,
            name = data.string("name") ?: slug,
            timezone = data.string("timezone") ?: "Europe/Paris",
            jumua = data.string("jumua"),
            hijriAdjustment = (data["hijriAdjustment"] as? JsonPrimitive)?.intOrNull ?: 0,
            calendar = calendar,
        )
    }

    private fun month(element: JsonElement): Map<String, List<String>>? =
        (element as? JsonObject)
            ?.mapValues { (_, day) -> (day as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty() }
            ?.filterValues { day -> day.size == TIMES_PER_DAY && day.all(::isTime) }

    private fun isTime(text: String): Boolean = Regex("""\d{1,2}:\d{2}""").matches(text)

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    /** The object literal after `confData =`, found by matching braces outside strings. */
    private fun configObject(html: String): JsonObject? {
        val start = MARKER.find(html)?.range?.last ?: return null
        val end = matchingBrace(html, start) ?: return null
        return runCatching { json.parseToJsonElement(html.substring(start, end + 1)).jsonObject }.getOrNull()
    }

    private fun matchingBrace(
        text: String,
        start: Int,
    ): Int? {
        var depth = 0
        var inString = false
        var escaped = false
        for (index in start until text.length) {
            val char = text[index]
            when {
                escaped -> escaped = false
                inString && char == BACKSLASH -> escaped = true
                char == '"' -> inString = !inString
                inString -> Unit
                char == '{' -> depth++
                char == '}' -> if (--depth == 0) return index
            }
        }
        return null
    }
}
