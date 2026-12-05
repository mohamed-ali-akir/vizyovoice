package dev.vizyovoice.adapters.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import dev.vizyovoice.domain.port.outbound.FoundVideo
import dev.vizyovoice.domain.port.outbound.VideoPage
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Draws the grid's views at the projector's size (1080p) with Robolectric's native graphics and saves them to
 * `build/screenshots/projector-grid.png`: two rows of four tiles, the second page of a search, one tile focused.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class VideoGridScreenshotTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    fun gridPage() {
        val titles =
            listOf(
                "Le secret du couscous comme au Maroc - le vrai goût traditionnel !",
                "Préparation du Couscous royal (agneau, poulet, merguez, légumes)",
                "Mon couscous de tous les jours",
                "Couscous aux légumes facile et rapide",
                "Le couscous de ma grand-mère",
                "Couscous au poulet à l'algérienne",
                "Couscous tfaya, oignons caramélisés",
            )
        val videos =
            titles.mapIndexed { i, title ->
                9 + i to
                    FoundVideo("vid%06dab".format(i), title, "Cuisiner Ensemble", 294_818L * (i + 1), "il y a ${i + 2} mois", "1$i:12")
            }
        val page = VideoPage("Recherche : couscous", videos, page = 1, pageCount = 3, byViews = true)
        val views = GridViews(context)
        val tiles = videos.mapIndexed { index, (number, video) -> views.tile(number, index, video) }
        tiles.forEachIndexed { i, tile -> tile.image.setImageBitmap(thumbnail(THUMB_COLORS[i % THUMB_COLORS.size])) }
        val root = views.page(page, tiles)
        tiles[1].view.onFocusChangeListener.onFocusChange(tiles[1].view, true)
        tiles[1].view.animate().cancel()
        tiles[1].view.scaleX = 1.06f
        tiles[1].view.scaleY = 1.06f

        val metrics = context.resources.displayMetrics
        val bitmap = render(root, metrics.widthPixels, metrics.heightPixels)
        bitmap.width shouldBe 1920
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "projector-grid.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
    }

    private fun render(
        view: View,
        width: Int,
        height: Int,
    ): Bitmap {
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, width, height)
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }

    /** A stand-in for a downloaded thumbnail: a flat colour at YouTube's 320 x 180. */
    private fun thumbnail(color: Int): Bitmap = Bitmap.createBitmap(320, 180, Bitmap.Config.RGB_565).apply { eraseColor(color) }

    private companion object {
        const val PNG_QUALITY = 100
        val THUMB_COLORS = listOf(Color.rgb(176, 96, 48), Color.rgb(60, 120, 80), Color.rgb(150, 60, 60), Color.rgb(70, 90, 150))
    }
}
