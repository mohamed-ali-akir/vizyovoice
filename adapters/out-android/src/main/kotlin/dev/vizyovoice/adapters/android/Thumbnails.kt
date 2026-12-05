package dev.vizyovoice.adapters.android

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Video thumbnails (320 x 180) from YouTube's image server, decoded in RGB 565 and kept for the pages of the current
 * list (24 at most), so that going back a page does not download them again.
 */
internal class Thumbnails(
    private val fetch: (String) -> ByteArray? = ::download,
) {
    private val cache = LruCache<String, Bitmap>(CACHE_SIZE)

    suspend fun load(id: String): Bitmap? {
        if (!VIDEO_ID.matches(id)) return null
        cache.get(id)?.let { return it }
        val bitmap = withContext(Dispatchers.IO) { fetch(url(id))?.let(::decode) } ?: return null
        cache.put(id, bitmap)
        return bitmap
    }

    companion object {
        private const val CACHE_SIZE = 24
        private const val TIMEOUT_MILLIS = 5_000
        private const val HTTP_OK = 200
        private val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")

        fun url(id: String) = "https://i.ytimg.com/vi/$id/mqdefault.jpg"

        private fun decode(bytes: ByteArray): Bitmap? =
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 })

        private fun download(url: String): ByteArray? =
            runCatching {
                val connection = URL(url).openConnection() as HttpURLConnection
                try {
                    connection.connectTimeout = TIMEOUT_MILLIS
                    connection.readTimeout = TIMEOUT_MILLIS
                    if (connection.responseCode == HTTP_OK) connection.inputStream.use { it.readBytes() } else null
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
    }
}
