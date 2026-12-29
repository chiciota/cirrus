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
import androidx.core.graphics.createBitmap
import io.github.chiciota.cirrus.ui.components.drawWeatherCondition
import io.github.chiciota.cirrus.ui.theme.WeatherInks

/**
 * Draws the same weather icons as the app into bitmaps, because a widget cannot run app code.
 *
 * The icon is drawn twice, once for its surfaces and once for its edges, with one pure channel for
 * each [Layer], and then split into white masks. The launcher tints them, which lets the widget
 * follow the dark theme without being drawn again.
 */
object WidgetIconRenderer {

    enum class Layer(internal val inks: WeatherInks, internal val channelShift: Int) {
        /** Sun, moon and lightning. */
        LIGHT(SurfaceInks, RED),
        CLOUD(SurfaceInks, GREEN),

        /** Whatever comes down from the cloud. */
        FALL(SurfaceInks, BLUE),
        LIGHT_EDGE(EdgeInks, RED),
        CLOUD_EDGE(EdgeInks, GREEN),
    }

    /** Only the layers this icon has: a clear sky needs no cloud. */
    fun render(weatherCode: Int?, isDay: Boolean, sizePx: Int): Map<Layer, Bitmap> =
        Layer.entries.groupBy { it.inks }.flatMap { (inks, layers) ->
            val pixels = draw(weatherCode, isDay, sizePx, inks)
            layers.mapNotNull { layer -> mask(pixels, layer, sizePx)?.let { layer to it } }
        }.toMap()

    private fun draw(weatherCode: Int?, isDay: Boolean, sizePx: Int, inks: WeatherInks): IntArray {
        val image = ImageBitmap(sizePx, sizePx)
        CanvasDrawScope().draw(
            density = Density(1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = Canvas(image),
            size = Size(sizePx.toFloat(), sizePx.toFloat()),
        ) {
            drawWeatherCondition(weatherCode, isDay, inks)
        }
        return IntArray(sizePx * sizePx).also {
            image.asAndroidBitmap().getPixels(it, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }

    private fun mask(pixels: IntArray, layer: Layer, sizePx: Int): Bitmap? {
        var isEmpty = true
        val white = IntArray(pixels.size) { index ->
            val pixel = pixels[index]
            val alpha = (pixel ushr 24) * ((pixel ushr layer.channelShift) and 0xFF) / 0xFF
            if (alpha > 0) isEmpty = false
            (alpha shl 24) or 0xFFFFFF
        }
        if (isEmpty) return null
        return createBitmap(sizePx, sizePx).apply {
            setPixels(white, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }
}

private const val RED = 16
private const val GREEN = 8
private const val BLUE = 0

/** Black belongs to no channel, but it still covers what lies behind it. */
private val NoInks = WeatherInks(
    sun = Color.Black,
    sunEdge = Color.Black,
    moon = Color.Black,
    moonEdge = Color.Black,
    cloud = Color.Black,
    cloudShade = Color.Black,
    cloudEdge = Color.Black,
    cloudBehind = Color.Black,
    rain = Color.Black,
    ice = Color.Black,
    snow = Color.Black,
    bolt = Color.Black,
    thermal = emptyList(),
    airQuality = emptyList(),
    moonLit = Color.Black,
    moonShadow = Color.Black,
)

private val SurfaceInks = NoInks.copy(
    sun = Color.Red,
    moon = Color.Red,
    bolt = Color.Red,
    cloud = Color.Green,
    // A darker channel becomes a more transparent mask, so the cloud keeps its shading.
    cloudShade = Color(0xFF00C400),
    rain = Color.Blue,
    ice = Color.Blue,
    snow = Color.Blue,
)

private val EdgeInks = NoInks.copy(
    sunEdge = Color.Red,
    moonEdge = Color.Red,
    cloudEdge = Color.Green,
    cloudBehind = Color(0xFF007800),
)
