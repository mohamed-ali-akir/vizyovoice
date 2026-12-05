package dev.vizyovoice.domain.model

import java.text.Normalizer
import java.time.LocalDate

/**
 * Kid mode, set by the parents from their phone: [dailyMinutes] of video a day (a spoken warning
 * [WARNING_MINUTES] before the end, then the projector goes to sleep), and, when [channels] is not empty, voice
 * searches only show videos of those YouTube channels.
 */
data class KidMode(
    val enabled: Boolean = false,
    val dailyMinutes: Int = DEFAULT_MINUTES,
    val channels: List<String> = emptyList(),
) {
    /** True when a video of [channel] may be shown. */
    fun allows(channel: String): Boolean = !enabled || channels.isEmpty() || channels.any { channelKey(it) == channelKey(channel) }

    val filtersChannels: Boolean get() = enabled && channels.isNotEmpty()

    companion object {
        const val DEFAULT_MINUTES = 60
        val MINUTES = 15..600
        const val WARNING_MINUTES = 5
        const val MAX_CHANNELS = 20
        const val MAX_CHANNEL_LENGTH = 60

        private val MARKS = Regex("\\p{Mn}+")
        private val NOT_LETTERS = Regex("[^a-z0-9]+")

        /** "Cuisine Ensemble", "cuisine-ensemble" and "CuisineEnsemble" name the same channel. */
        fun channelKey(name: String): String =
            Normalizer
                .normalize(name, Normalizer.Form.NFD)
                .replace(MARKS, "")
                .lowercase()
                .replace(NOT_LETTERS, "")
    }
}

/** Minutes of video counted on [date]. */
data class KidUsage(
    val date: LocalDate,
    val minutes: Int,
)

/** The settings and what is left today, for the parents' phone. */
data class KidModeStatus(
    val mode: KidMode,
    val usedToday: Int,
)
