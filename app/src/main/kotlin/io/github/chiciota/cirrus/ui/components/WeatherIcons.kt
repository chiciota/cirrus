package io.github.chiciota.cirrus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WeatherConditionIcon(
    weatherCode: Int?,
    isDay: Boolean,
    tint: Color,
    accentTint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = Stroke(
            width = this.size.minDimension * 0.085f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        when (weatherCode) {
            0, 1 -> if (isDay) {
                drawSun(color = accentTint, stroke = stroke, scale = 1f, centerOffset = Offset.Zero)
            } else {
                drawCrescentMoon(color = accentTint, stroke = stroke)
            }

            2 -> {
                if (isDay) {
                    drawSun(
                        color = accentTint,
                        stroke = stroke,
                        scale = 0.62f,
                        centerOffset = Offset(-this.size.width * 0.16f, -this.size.height * 0.16f),
                    )
                } else {
                    drawCrescentMoon(
                        color = accentTint,
                        stroke = stroke,
                        scale = 0.58f,
                        centerOffset = Offset(-this.size.width * 0.16f, -this.size.height * 0.16f),
                    )
                }
                drawCloud(color = tint, stroke = stroke, yShift = this.size.height * 0.10f)
            }

            3 -> drawCloud(color = tint, stroke = stroke, yShift = 0f)

            45, 48 -> {
                drawCloud(color = tint, stroke = stroke, yShift = -this.size.height * 0.08f)
                drawFogLines(color = accentTint, strokeWidth = stroke.width)
            }

            51, 53, 55, 61, 63, 65, 80, 81, 82 -> {
                drawCloud(color = tint, stroke = stroke, yShift = -this.size.height * 0.10f)
                drawRainDrops(color = accentTint, strokeWidth = stroke.width)
            }

            56, 57, 66, 67 -> {
                drawCloud(color = tint, stroke = stroke, yShift = -this.size.height * 0.10f)
                drawRainDrops(color = accentTint, strokeWidth = stroke.width, count = 2)
                drawSnowDot(
                    color = tint,
                    center = Offset(this.size.width * 0.68f, this.size.height * 0.80f),
                    radius = this.size.minDimension * 0.06f,
                )
            }

            71, 73, 75, 77, 85, 86 -> {
                drawCloud(color = tint, stroke = stroke, yShift = -this.size.height * 0.10f)
                drawSnowFlakes(color = accentTint, radius = this.size.minDimension * 0.055f)
            }

            95, 96, 99 -> {
                drawCloud(color = tint, stroke = stroke, yShift = -this.size.height * 0.12f)
                drawLightning(color = accentTint, stroke = stroke)
            }

            else -> drawCloud(color = tint, stroke = stroke, yShift = 0f)
        }
    }
}

@Composable
fun RefreshIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val inset = w * 0.18f
        drawArc(
            color = tint,
            startAngle = -55f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2f, h - inset * 2f),
            style = stroke,
        )
        val arrow = Path().apply {
            moveTo(w * 0.72f, h * 0.14f)
            lineTo(w * 0.78f, h * 0.34f)
            lineTo(w * 0.58f, h * 0.34f)
        }
        drawPath(arrow, color = tint, style = stroke)
    }
}

@Composable
fun OfflineCloudIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = Stroke(
            width = this.size.minDimension * 0.07f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        drawCloud(color = tint.copy(alpha = 0.85f), stroke = stroke, yShift = 0f)
        drawLine(
            color = tint,
            start = Offset(this.size.width * 0.22f, this.size.height * 0.22f),
            end = Offset(this.size.width * 0.78f, this.size.height * 0.78f),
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

private fun DrawScope.drawSun(
    color: Color,
    stroke: Stroke,
    scale: Float,
    centerOffset: Offset,
) {
    val cx = size.width * 0.5f + centerOffset.x
    val cy = size.height * 0.5f + centerOffset.y
    val radius = size.minDimension * 0.21f * scale
    drawCircle(color = color, radius = radius, center = Offset(cx, cy), style = stroke)

    val rayInner = size.minDimension * 0.32f * scale
    val rayOuter = size.minDimension * 0.42f * scale
    for (i in 0 until 8) {
        val angle = i * (PI / 4.0)
        val sx = cx + (cos(angle) * rayInner).toFloat()
        val sy = cy + (sin(angle) * rayInner).toFloat()
        val ex = cx + (cos(angle) * rayOuter).toFloat()
        val ey = cy + (sin(angle) * rayOuter).toFloat()
        drawLine(
            color = color,
            start = Offset(sx, sy),
            end = Offset(ex, ey),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawCrescentMoon(
    color: Color,
    stroke: Stroke,
    scale: Float = 1f,
    centerOffset: Offset = Offset.Zero,
) {
    val w = size.width * scale
    val h = size.height * scale
    val ox = (size.width - w) * 0.5f + centerOffset.x
    val oy = (size.height - h) * 0.5f + centerOffset.y

    val path = Path().apply {
        moveTo(ox + w * 0.62f, oy + h * 0.18f)
        cubicTo(
            ox + w * 0.30f, oy + h * 0.20f,
            ox + w * 0.18f, oy + h * 0.52f,
            ox + w * 0.38f, oy + h * 0.74f,
        )
        cubicTo(
            ox + w * 0.54f, oy + h * 0.88f,
            ox + w * 0.78f, oy + h * 0.80f,
            ox + w * 0.84f, oy + h * 0.62f,
        )
        cubicTo(
            ox + w * 0.60f, oy + h * 0.68f,
            ox + w * 0.44f, oy + h * 0.46f,
            ox + w * 0.62f, oy + h * 0.18f,
        )
        close()
    }
    drawPath(path = path, color = color, style = stroke)
}

private fun DrawScope.drawCloud(
    color: Color,
    stroke: Stroke,
    yShift: Float,
) {
    val w = size.width
    val h = size.height
    val baseY = h * 0.68f + yShift
    val path = Path().apply {
        moveTo(w * 0.26f, baseY)
        lineTo(w * 0.74f, baseY)
        cubicTo(
            w * 0.88f, baseY,
            w * 0.90f, baseY - h * 0.24f,
            w * 0.72f, baseY - h * 0.26f,
        )
        cubicTo(
            w * 0.68f, baseY - h * 0.46f,
            w * 0.38f, baseY - h * 0.46f,
            w * 0.34f, baseY - h * 0.24f,
        )
        cubicTo(
            w * 0.16f, baseY - h * 0.24f,
            w * 0.14f, baseY,
            w * 0.26f, baseY,
        )
        close()
    }
    drawPath(path = path, color = color, style = stroke)
}

private fun DrawScope.drawFogLines(color: Color, strokeWidth: Float) {
    val w = size.width
    val h = size.height
    drawLine(
        color = color,
        start = Offset(w * 0.20f, h * 0.76f),
        end = Offset(w * 0.80f, h * 0.76f),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color.copy(alpha = 0.75f),
        start = Offset(w * 0.28f, h * 0.88f),
        end = Offset(w * 0.72f, h * 0.88f),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawRainDrops(color: Color, strokeWidth: Float, count: Int = 3) {
    val w = size.width
    val h = size.height
    val xs = if (count == 2) listOf(0.34f, 0.50f) else listOf(0.32f, 0.50f, 0.68f)
    xs.forEach { x ->
        drawLine(
            color = color,
            start = Offset(w * x, h * 0.72f),
            end = Offset(w * (x - 0.06f), h * 0.88f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawSnowFlakes(color: Color, radius: Float) {
    val w = size.width
    val h = size.height
    drawSnowDot(color, Offset(w * 0.32f, h * 0.78f), radius)
    drawSnowDot(color, Offset(w * 0.50f, h * 0.86f), radius)
    drawSnowDot(color, Offset(w * 0.68f, h * 0.78f), radius)
}

private fun DrawScope.drawSnowDot(color: Color, center: Offset, radius: Float) {
    drawCircle(color = color, radius = radius, center = center)
}

private fun DrawScope.drawLightning(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val bolt = Path().apply {
        moveTo(w * 0.54f, h * 0.62f)
        lineTo(w * 0.42f, h * 0.78f)
        lineTo(w * 0.53f, h * 0.78f)
        lineTo(w * 0.45f, h * 0.94f)
    }
    drawPath(bolt, color = color, style = stroke)
}

@Composable
fun TemperatureRangeBar(
    dayMin: Double?,
    dayMax: Double?,
    weekMin: Double,
    weekMax: Double,
    trackColor: Color,
    fillColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val h = size.height
        val w = size.width
        val corner = CornerRadius(h / 2f, h / 2f)

        drawRoundRect(
            color = trackColor,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = corner,
        )

        if (dayMin == null || dayMax == null) return@Canvas
        val span = (weekMax - weekMin).coerceAtLeast(1.0)
        val startFraction = ((dayMin - weekMin) / span).toFloat().coerceIn(0f, 1f)
        val endFraction = ((dayMax - weekMin) / span).toFloat().coerceIn(startFraction, 1f)
        val startX = w * startFraction
        val fillWidth = (w * (endFraction - startFraction)).coerceAtLeast(h)
        val clampedStartX = startX.coerceAtMost((w - fillWidth).coerceAtLeast(0f))

        drawRoundRect(
            color = fillColor,
            topLeft = Offset(clampedStartX, 0f),
            size = Size(fillWidth, h),
            cornerRadius = corner,
        )
    }
}
