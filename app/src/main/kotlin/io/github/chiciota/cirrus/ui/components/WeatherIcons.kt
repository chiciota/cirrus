package io.github.chiciota.cirrus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.ui.theme.WeatherInks
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WeatherConditionIcon(
    weatherCode: Int?,
    isDay: Boolean,
    inks: WeatherInks,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        drawWeatherCondition(weatherCode, isDay, inks)
    }
}

/** Fills the whole drawing area. Also used to draw the icons of the home screen widget. */
fun DrawScope.drawWeatherCondition(weatherCode: Int?, isDay: Boolean, inks: WeatherInks) {
    val pen = WeatherPen(this, inks)
    when (weatherCode) {
        0, 1 -> pen.light(isDay, x = 0.5f, y = 0.5f, scale = 1f)

        2 -> {
            pen.light(isDay, x = 0.36f, y = 0.36f, scale = 0.74f)
            pen.cloud(x = 0.55f, y = 0.60f, scale = 0.84f)
        }

        45, 48 -> {
            pen.cloud(x = 0.5f, y = 0.36f, scale = 0.86f)
            pen.fogBanks()
        }

        51, 53, 55 -> {
            pen.cloud()
            pen.drizzle()
        }

        61, 63 -> {
            pen.cloud()
            pen.rain(0.32f, 0.50f, 0.68f)
        }

        65 -> {
            pen.cloudBehind()
            pen.cloud()
            pen.rain(0.27f, 0.43f, 0.59f, 0.75f)
        }

        80, 81, 82 -> {
            pen.light(isDay, x = 0.33f, y = 0.27f, scale = 0.62f)
            pen.cloud(x = 0.55f, y = 0.44f, scale = 0.80f)
            if (weatherCode == 82) pen.rain(0.33f, 0.47f, 0.61f, 0.75f) else pen.rain(0.38f, 0.55f, 0.72f)
        }

        // The one that sends people to hospital: rain and an ice crystal, in the colour of ice.
        56, 57, 66, 67 -> {
            pen.cloud()
            pen.rain(0.30f, 0.46f)
            pen.crystal(x = 0.71f, y = 0.80f, radius = 0.135f, color = inks.ice)
        }

        71, 73, 75, 77 -> {
            pen.cloud()
            pen.snow(0.29f, 0.50f, 0.71f)
        }

        85, 86 -> {
            pen.light(isDay, x = 0.33f, y = 0.27f, scale = 0.62f)
            pen.cloud(x = 0.55f, y = 0.44f, scale = 0.80f)
            pen.snow(0.36f, 0.55f, 0.74f)
        }

        95, 96, 99 -> {
            pen.cloudBehind()
            pen.cloud()
            pen.bolt()
            if (weatherCode == 95) pen.rain(0.28f, 0.76f) else pen.hail(0.28f, 0.76f)
        }

        else -> {
            pen.cloudBehind(x = 0.63f, y = 0.42f)
            pen.cloud(x = 0.46f, y = 0.56f, scale = 0.90f)
        }
    }
}

/** Draws in shares of the icon's side. Light first, cloud over it, and whatever falls last. */
private class WeatherPen(private val scope: DrawScope, private val inks: WeatherInks) {
    private val side = scope.size.minDimension
    private val edgeWidth = side * 0.05f

    fun light(isDay: Boolean, x: Float, y: Float, scale: Float) =
        if (isDay) sun(x, y, scale) else moon(x, y, scale)

    private fun sun(x: Float, y: Float, scale: Float) {
        val center = Offset(x * side, y * side)
        val radius = side * 0.215f * scale
        repeat(SUN_RAYS) { index ->
            val angle = index * 2 * PI / SUN_RAYS
            val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
            scope.drawLine(
                color = if (inks.sunEdge == Color.Transparent) inks.sun else inks.sunEdge,
                start = center + direction * (side * 0.325f * scale),
                end = center + direction * (side * 0.425f * scale),
                strokeWidth = side * 0.07f * scale,
                cap = StrokeCap.Round,
            )
        }
        scope.drawCircle(inks.sunEdge, radius + edgeWidth / 2f, center)
        scope.drawCircle(inks.sun, radius - edgeWidth / 2f * inks.sunEdge.alpha, center)
    }

    private fun moon(x: Float, y: Float, scale: Float) {
        val center = Offset(x * side, y * side)
        val radius = side * 0.34f * scale
        val disc = Path().apply { addOval(Rect(center, radius)) }
        val bite = Path().apply {
            addOval(Rect(center + Offset(radius * 0.52f, -radius * 0.34f), radius * 0.86f))
        }
        val crescent = Path().apply { op(disc, bite, PathOperation.Difference) }
        scope.drawPath(crescent, inks.moonEdge, style = Stroke(edgeWidth, join = StrokeJoin.Round))
        scope.drawPath(crescent, inks.moon)
    }

    fun cloudBehind(x: Float = 0.66f, y: Float = 0.29f) {
        val shape = cloudShape(x, y, scale = 0.66f)
        scope.drawPath(shape, inks.cloudBehind)
    }

    fun cloud(x: Float = 0.5f, y: Float = 0.40f, scale: Float = 0.92f) {
        val shape = cloudShape(x, y, scale)
        // The inner half of these strokes disappears under the fill, which joins the round parts.
        scope.drawPath(shape, inks.cloudEdge, style = Stroke(edgeWidth * 2f, join = StrokeJoin.Round))
        val height = side * 0.27f * scale
        scope.drawPath(
            path = shape,
            brush = Brush.verticalGradient(
                0f to inks.cloud,
                0.45f to inks.cloud,
                1f to inks.cloudShade,
                startY = y * side - height,
                endY = y * side + height,
            ),
        )
    }

    /** Three round tops on a flat base, centred on [x], [y]. */
    private fun cloudShape(x: Float, y: Float, scale: Float) = Path().apply {
        fun at(dx: Float, dy: Float) = Offset((x + dx * scale) * side, (y + dy * scale) * side)
        addOval(Rect(at(-0.215f, 0.055f), side * 0.165f * scale))
        addOval(Rect(at(-0.02f, -0.065f), side * 0.235f * scale))
        addOval(Rect(at(0.235f, 0.055f), side * 0.170f * scale))
        val base = Rect(at(-0.40f, -0.02f), at(0.425f, 0.245f))
        addRoundRect(RoundRect(base, CornerRadius(base.height / 2f)))
    }

    fun rain(vararg xs: Float) = xs.forEachIndexed { index, x ->
        val top = if (index % 2 == 0) 0.735f else 0.785f
        streak(x + 0.02f, top, x - 0.035f, top + 0.15f, inks.rain, width = 0.072f)
    }

    fun drizzle() {
        listOf(0.32f to 0.755f, 0.50f to 0.835f, 0.68f to 0.755f).forEach { (x, y) ->
            streak(x + 0.008f, y, x - 0.012f, y + 0.055f, inks.rain, width = 0.072f)
        }
    }

    fun snow(vararg xs: Float) = xs.forEachIndexed { index, x ->
        crystal(x, if (index % 2 == 0) 0.77f else 0.87f, radius = 0.085f, color = inks.snow)
    }

    fun hail(vararg xs: Float) = xs.forEach { x ->
        scope.drawCircle(inks.ice, side * 0.055f, Offset(x * side, 0.82f * side))
    }

    /** A six-pointed crystal: three strokes through one point. */
    fun crystal(x: Float, y: Float, radius: Float, color: Color) {
        val center = Offset(x * side, y * side)
        repeat(3) { index ->
            val angle = PI / 2 + index * PI / 3
            val arm = Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (radius * side)
            scope.drawLine(color, center - arm, center + arm, side * 0.05f, StrokeCap.Round)
        }
    }

    fun fogBanks() {
        val bank = if (inks.cloudEdge == Color.Transparent) inks.cloudShade else inks.cloudEdge
        streak(0.17f, 0.735f, 0.67f, 0.735f, bank, width = 0.075f)
        streak(0.80f, 0.735f, 0.83f, 0.735f, bank, width = 0.075f)
        streak(0.30f, 0.885f, 0.78f, 0.885f, bank, width = 0.075f)
    }

    fun bolt() {
        val shape = Path().apply {
            moveTo(side * 0.57f, side * 0.52f)
            lineTo(side * 0.39f, side * 0.77f)
            lineTo(side * 0.505f, side * 0.77f)
            lineTo(side * 0.44f, side * 0.98f)
            lineTo(side * 0.645f, side * 0.685f)
            lineTo(side * 0.525f, side * 0.685f)
            close()
        }
        scope.drawPath(shape, inks.bolt, style = Stroke(side * 0.03f, join = StrokeJoin.Round))
        scope.drawPath(shape, inks.bolt)
    }

    private fun streak(x1: Float, y1: Float, x2: Float, y2: Float, color: Color, width: Float) =
        scope.drawLine(
            color = color,
            start = Offset(x1 * side, y1 * side),
            end = Offset(x2 * side, y2 * side),
            strokeWidth = side * width,
            cap = StrokeCap.Round,
        )
}

@Composable
fun OfflineCloudIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val side = this.size.minDimension
        val stroke = Stroke(width = side * 0.07f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val cloud = Path().apply {
            moveTo(side * 0.26f, side * 0.70f)
            lineTo(side * 0.74f, side * 0.70f)
            cubicTo(side * 0.88f, side * 0.70f, side * 0.90f, side * 0.46f, side * 0.72f, side * 0.44f)
            cubicTo(side * 0.68f, side * 0.24f, side * 0.38f, side * 0.24f, side * 0.34f, side * 0.46f)
            cubicTo(side * 0.16f, side * 0.46f, side * 0.14f, side * 0.70f, side * 0.26f, side * 0.70f)
            close()
        }
        drawPath(cloud, tint.copy(alpha = 0.85f), style = stroke)
        drawLine(
            color = tint,
            start = Offset(side * 0.22f, side * 0.22f),
            end = Offset(side * 0.78f, side * 0.78f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun AlertTriangleIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val tri = Path().apply {
            moveTo(w * 0.50f, h * 0.14f)
            lineTo(w * 0.88f, h * 0.84f)
            lineTo(w * 0.12f, h * 0.84f)
            close()
        }
        drawPath(tri, color = tint, style = stroke)
        drawLine(
            color = tint,
            start = Offset(w * 0.50f, h * 0.40f),
            end = Offset(w * 0.50f, h * 0.60f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = tint,
            radius = w * 0.055f,
            center = Offset(w * 0.50f, h * 0.72f),
        )
    }
}

private const val SUN_RAYS = 8
