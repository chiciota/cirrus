package io.github.chiciota.cirrus.widget

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.chiciota.cirrus.ui.components.drawWeatherCondition

/**
 * Draws the same weather icons as the app into bitmaps, because a widget cannot run app code.
 *
 * Each icon has two colors, so it becomes two white layers. The launcher tints them, which lets
 * the widget follow the dark theme without being drawn again.
 */
object WidgetIconRenderer {

    enum class Layer { MAIN, ACCENT }

    fun render(weatherCode: Int?, isDay: Boolean, layer: Layer, sizePx: Int): Bitmap {
        val image = ImageBitmap(sizePx, sizePx)
        CanvasDrawScope().draw(
            density = Density(1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = Canvas(image),
            size = Size(sizePx.toFloat(), sizePx.toFloat()),
        ) {
            drawWeatherCondition(
                weatherCode = weatherCode,
                isDay = isDay,
                tint = if (layer == Layer.MAIN) Color.White else Color.Transparent,
                accentTint = if (layer == Layer.ACCENT) Color.White else Color.Transparent,
            )
        }
        return image.asAndroidBitmap()
    }
}
