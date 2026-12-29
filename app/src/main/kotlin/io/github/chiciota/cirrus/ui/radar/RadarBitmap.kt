package io.github.chiciota.cirrus.ui.radar

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import androidx.core.graphics.createBitmap

/** Joins the tiles of one frame into a single picture for the map. */
internal class RadarBitmap {
    private var bitmap: Bitmap? = null

    class Result(val bitmap: Bitmap, val hasEchoes: Boolean)

    /**
     * Draws [image] over the previous one. The bitmap is reused, because playback needs a few
     * megabytes twice a second, so the caller must be done with it before asking for the next.
     */
    fun draw(image: RadarImage): Result {
        val target = bitmapFor(image.grid.columns * TILE_PX, image.grid.rows * TILE_PX)
        val canvas = Canvas(target)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        image.grid.tiles.forEachIndexed { index, tile ->
            val png = image.tiles[tile] ?: return@forEachIndexed
            val decoded = BitmapFactory.decodeByteArray(png, 0, png.size) ?: return@forEachIndexed
            canvas.drawBitmap(
                decoded,
                (index % image.grid.columns * TILE_PX).toFloat(),
                (index / image.grid.columns * TILE_PX).toFloat(),
                null,
            )
            decoded.recycle()
        }
        return Result(target, target.hasEchoes())
    }

    private fun bitmapFor(width: Int, height: Int): Bitmap {
        bitmap?.let { if (it.width == width && it.height == height) return it }
        return createBitmap(width, height).also { bitmap = it }
    }

    /** Looks at one line in four: rain areas are far larger than that. */
    private fun Bitmap.hasEchoes(): Boolean {
        val line = IntArray(width)
        for (y in 0 until height step ECHO_STEP) {
            getPixels(line, 0, width, 0, y, width, 1)
            if (line.any { Color.alpha(it) != 0 }) return true
        }
        return false
    }

    private companion object {
        const val TILE_PX = 512
        const val ECHO_STEP = 4
    }
}
