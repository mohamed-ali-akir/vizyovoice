package dev.vizyovoice.adapters.android

import dev.vizyovoice.domain.port.outbound.FoundVideo
import dev.vizyovoice.domain.port.outbound.VideoPage
import java.util.Locale

/** Texts of the video grid, kept apart from the views so that the JVM tests read them directly. */
internal object GridText {
    private const val THOUSAND = 1_000L
    private const val MILLION = 1_000_000L
    private const val BILLION = 1_000_000_000L
    private const val ONE_DECIMAL_BELOW = 10

    /** 950 -> "950 vues", 294 818 -> "294 k vues", 1 234 567 -> "1,2 M vues"; nothing for a live stream. */
    fun views(count: Long?): String =
        when {
            count == null -> ""
            count <= 1 -> "$count vue"
            count < THOUSAND -> "$count vues"
            count < MILLION -> "${compact(count.toDouble() / THOUSAND)} k vues"
            count < BILLION -> "${compact(count.toDouble() / MILLION)} M vues"
            else -> "${compact(count.toDouble() / BILLION)} Md vues"
        }

    private fun compact(value: Double): String =
        if (value >= ONE_DECIMAL_BELOW) {
            value.toLong().toString()
        } else {
            String.format(Locale.FRANCE, "%.1f", value).removeSuffix(",0")
        }

    /** "294 k vues · il y a 9 m." — only the parts the page gave. */
    fun stats(video: FoundVideo): String = listOf(views(video.views), video.published).filter(String::isNotBlank).joinToString(" · ")

    fun pageLine(page: VideoPage): String {
        val position = if (page.pageCount > 1) "Page ${page.page + 1} sur ${page.pageCount}" else "${page.videos.size} vidéos"
        return if (page.byViews) "$position · les plus vues d'abord" else position
    }

    /** One line under the title: where we are in the list, and how to choose. */
    fun hint(page: VideoPage): String {
        val first = page.videos.firstOrNull()?.first ?: 1
        val pages = if (page.pageCount > 1) " · ◀ ▶ pages" else ""
        return "${pageLine(page)}   —   Dites « mets la $first »$pages · Retour : fermer"
    }
}
