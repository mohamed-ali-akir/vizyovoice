package dev.vizyovoice.remote.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import dev.vizyovoice.remote.ui.share.PhotoPreparer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.max

/**
 * A phone photo (often 12 MP, several MB, rotated by EXIF) becomes a JPEG of at most [MAX_SIDE] pixels, upright,
 * under the projector's 3 MB bound: the projector only decodes what fits its screen.
 */
class AndroidPhotoPreparer(
    private val resolver: ContentResolver,
) : PhotoPreparer {
    override suspend fun jpeg(uri: String): ByteArray? =
        withContext(Dispatchers.IO) {
            val bitmap =
                try {
                    decode(Uri.parse(uri))
                } catch (_: IOException) {
                    null
                } catch (_: SecurityException) {
                    null
                } catch (_: IllegalArgumentException) {
                    null
                } ?: return@withContext null
            try {
                compress(bitmap)
            } finally {
                bitmap.recycle()
            }
        }

    private fun decode(uri: Uri): Bitmap? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder applies the EXIF rotation itself.
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                val largest = max(info.size.width, info.size.height)
                if (largest > MAX_SIDE) {
                    val ratio = MAX_SIDE.toFloat() / largest
                    decoder.setTargetSize((info.size.width * ratio).toInt(), (info.size.height * ratio).toInt())
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            // Android 8: sampled decode, EXIF rotation not applied (rare on such phones, the photo stays readable).
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
            resolver
                .openInputStream(
                    uri,
                )?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
        }

    private fun compress(bitmap: Bitmap): ByteArray? {
        var quality = START_QUALITY
        while (quality >= MIN_QUALITY) {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            if (out.size() <= MAX_BYTES) return out.toByteArray()
            quality -= QUALITY_STEP
        }
        return null
    }

    private companion object {
        const val MAX_SIDE = 1920
        const val MAX_BYTES = 2_800_000
        const val START_QUALITY = 85
        const val MIN_QUALITY = 45
        const val QUALITY_STEP = 10
    }
}
