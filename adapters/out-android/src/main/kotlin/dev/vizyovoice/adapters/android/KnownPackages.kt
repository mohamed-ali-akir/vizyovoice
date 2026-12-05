package dev.vizyovoice.adapters.android

import dev.vizyovoice.domain.model.KnownApp

/**
 * Android package names of the known apps, most preferred first (TV build before phone build).
 * This is the only place where package names live; the manifest <queries> must list the same ones.
 */
object KnownPackages {
    /** SmartTube builds, newest naming first. It plays YouTube without ads and opens the same youtube.com links. */
    private val SMARTTUBE =
        listOf(
            "org.smarttube.stable",
            "org.smarttube.beta",
            "com.teamsmart.videomanager.tv",
            "com.liskovsoft.smarttubetv.beta",
            "com.liskovsoft.smarttubetv",
        )

    /** YouTube actions go to SmartTube when it is installed (ADR-014), to the official app otherwise. */
    val byApp: Map<KnownApp, List<String>> =
        mapOf(
            KnownApp.YOUTUBE to SMARTTUBE + listOf("com.google.android.youtube.tv", "com.google.android.youtube"),
            KnownApp.NETFLIX to listOf("com.netflix.ninja", "com.netflix.mediaclient"),
            KnownApp.KODI to listOf("org.xbmc.kodi"),
            KnownApp.SMARTTUBE to SMARTTUBE,
            // The TV and phone builds of these apps share one package name.
            KnownApp.ARTE to listOf("tv.arte.plus7"),
            KnownApp.FRANCE_TV to listOf("fr.francetv.pluzz"),
            KnownApp.PLUTO_TV to listOf("tv.pluto.android"),
            KnownApp.MOLOTOV to listOf("tv.molotov.app"),
            KnownApp.JELLYFIN to listOf("org.jellyfin.androidtv", "org.jellyfin.mobile"),
        )

    /** First package of [app] accepted by [isLaunchable], or null. */
    fun resolve(
        app: KnownApp,
        isLaunchable: (String) -> Boolean,
    ): String? = byApp[app].orEmpty().firstOrNull(isLaunchable)
}

/** Volume conversions between the domain's 0..100 % and the device's stream indexes. */
object VolumeScale {
    fun toPercent(
        index: Int,
        max: Int,
    ): Int = if (max <= 0) 0 else Math.round(index * PERCENT.toFloat() / max).coerceIn(0, PERCENT)

    fun toIndex(
        percent: Int,
        max: Int,
    ): Int = Math.round(percent.coerceIn(0, PERCENT) * max.toFloat() / PERCENT).coerceIn(0, max)

    /**
     * Stream index for a requested [percent] when the stream is at [currentIndex]. Rounding alone would turn a
     * small change ("+5 %" on a 15-step stream) into no change at all: any request that differs from the current
     * level moves at least one step toward it.
     */
    fun targetIndex(
        percent: Int,
        currentIndex: Int,
        max: Int,
    ): Int {
        val target = toIndex(percent, max)
        val current = toPercent(currentIndex, max)
        return when {
            target != currentIndex || percent.coerceIn(0, PERCENT) == current -> target
            percent > current -> (currentIndex + 1).coerceAtMost(max)
            else -> (currentIndex - 1).coerceAtLeast(0)
        }
    }

    private const val PERCENT = 100
}

/** YouTube search deep link (handled by both the TV and the phone YouTube apps). */
object SearchLinks {
    private val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")

    fun youtube(query: String): String = "https://www.youtube.com/results?search_query=" + java.net.URLEncoder.encode(query, "UTF-8")

    /** Watch link that starts playback; null for anything that is not a YouTube video id (never built from free text). */
    fun youtubeVideo(videoId: String): String? = videoId.takeIf { VIDEO_ID.matches(it) }?.let { "https://www.youtube.com/watch?v=$it" }
}
