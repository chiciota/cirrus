package io.github.chiciota.cirrus.ui.components

import android.util.LruCache
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.toIntSize
import kotlin.math.max

/**
 * Draws [draw] once into a picture and keeps the picture, also while its screen is closed.
 *
 * Only for a long, detailed outline that stands still. A border with hundreds of points costs the
 * phone more than 10 ms when a screen comes back; simple shapes such as the weather icons are faster
 * without this. Every other size or [key] is another picture.
 *
 * @param key everything the drawing depends on, apart from its size
 */
internal fun Modifier.keptDrawing(key: Any, draw: DrawScope.() -> Unit): Modifier = drawWithCache {
    val picture = KeptDrawings.getOrDraw(this, key, draw)
    onDrawBehind { drawImage(picture) }
}

private object KeptDrawings {
    private data class Key(val drawing: Any, val width: Int, val height: Int, val density: Float)

    private val pictures = object : LruCache<Key, ImageBitmap>(MAX_BYTES) {
        override fun sizeOf(key: Key, value: ImageBitmap) = value.width * value.height * BYTES_PER_PIXEL
    }

    fun getOrDraw(scope: CacheDrawScope, drawing: Any, draw: DrawScope.() -> Unit): ImageBitmap {
        val size = scope.size.toIntSize()
        val key = Key(drawing, max(size.width, 1), max(size.height, 1), scope.density)
        return pictures[key] ?: ImageBitmap(key.width, key.height).also { picture ->
            CanvasDrawScope().draw(scope, scope.layoutDirection, Canvas(picture), scope.size, draw)
            pictures.put(key, picture)
        }
    }

    private const val BYTES_PER_PIXEL = 4
    private const val MAX_BYTES = 4 * 1024 * 1024
}
