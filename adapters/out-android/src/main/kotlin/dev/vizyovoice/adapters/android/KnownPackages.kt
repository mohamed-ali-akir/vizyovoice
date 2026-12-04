package dev.vizyovoice.adapters.android

import dev.vizyovoice.domain.model.KnownApp

/**
 * Android package names of the known apps, most preferred first (TV build before phone build).
 * This is the only place where package names live; the manifest <queries> must list the same ones.
 */
object KnownPackages {
    val byApp: Map<KnownApp, List<String>> =
        mapOf(
            KnownApp.YOUTUBE to listOf("com.google.android.youtube.tv", "com.google.android.youtube"),
            KnownApp.NETFLIX to listOf("com.netflix.ninja", "com.netflix.mediaclient"),
            KnownApp.KODI to listOf("org.xbmc.kodi"),
            KnownApp.SMARTTUBE to
                listOf("com.teamsmart.videomanager.tv", "com.liskovsoft.smarttubetv.beta", "com.liskovsoft.smarttubetv"),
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

    private const val PERCENT = 100
}

/** YouTube search deep link (handled by both the TV and the phone YouTube apps). */
object SearchLinks {
    fun youtube(query: String): String = "https://www.youtube.com/results?search_query=" + java.net.URLEncoder.encode(query, "UTF-8")
}
