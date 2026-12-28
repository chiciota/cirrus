package io.github.chiciota.cirrus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.domain.ChartScale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Small, silent pictures for the detail cards. Each one repeats what the card already says in text,
 * so none of them carries semantics of its own.
 */

private val SparkHeight = 28.dp

/** Bars for the coming hours. A missing hour leaves a gap; a dry hour is a dot on the baseline. */
@Composable
fun SparkBars(
    values: List<Double?>,
    scaleMax: Double,
    color: Color,
    trackColor: Color,
    reveal: () -> Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(SparkHeight)) {
        if (values.isEmpty()) return@Canvas
        val slot = size.width / values.size
        val barWidth = min(slot - 2.dp.toPx(), 6.dp.toPx()).coerceAtLeast(1f)
        val dot = 2.dp.toPx()
        val radius = CornerRadius(barWidth / 2f)
        values.forEachIndexed { index, value ->
            if (value == null) return@forEachIndexed
            val left = slot * index + (slot - barWidth) / 2f
            val height = (value / scaleMax).coerceIn(0.0, 1.0).toFloat() * size.height * reveal()
            val isDry = value <= 0.0
            val drawn = max(height, dot)
            drawRoundRect(
                color = if (isDry) trackColor else color,
                topLeft = Offset(left, size.height - drawn),
                size = Size(barWidth, drawn),
                cornerRadius = radius,
            )
        }
    }
}

@Composable
fun SparkLine(
    values: List<Double?>,
    scale: ChartScale,
    color: Color,
    surface: Color,
    reveal: () -> Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(SparkHeight)) {
        if (values.size < 2) return@Canvas
        val inset = 4.dp.toPx()
        val plotHeight = size.height - inset * 2f
        fun x(index: Int) = inset + (size.width - inset * 2f) * index / (values.size - 1)
        fun y(value: Double) = inset + plotHeight * (1f - scale.fraction(value))

        clipRect(right = size.width * reveal()) {
            smoothPaths(values, ::x, ::y).forEach { path ->
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            values.first()?.let { now ->
                drawCircle(surface, 5.dp.toPx(), Offset(x(0), y(now)))
                drawCircle(color, 3.dp.toPx(), Offset(x(0), y(now)))
            }
        }
    }
}

/** A quiet track with a marker, for values on a known scale such as UV or air quality. */
@Composable
fun LevelMeter(
    fraction: Float,
    color: Color,
    trackColor: Color,
    reveal: () -> Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(6.dp)) {
        val corner = CornerRadius(size.height / 2f)
        drawRoundRect(trackColor, cornerRadius = corner)
        val width = size.width * fraction.coerceIn(0f, 1f) * reveal()
        drawRoundRect(
            color = color,
            size = Size(max(width, size.height), size.height),
            cornerRadius = corner,
        )
    }
}

/** The arrow points where the wind is going; [fromDegrees] is where it comes from. */
@Composable
fun WindDial(
    fromDegrees: () -> Float,
    color: Color,
    trackColor: Color,
    reveal: () -> Float,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val radius = this.size.minDimension / 2f
        repeat(DIAL_TICKS) { index ->
            val angle = index * 2 * PI / DIAL_TICKS
            val direction = Offset(sin(angle).toFloat(), -cos(angle).toFloat())
            val isCardinal = index % (DIAL_TICKS / 4) == 0
            val length = if (isCardinal) 6.dp.toPx() else 3.dp.toPx()
            drawLine(
                color = trackColor,
                start = center + direction * (radius - length),
                end = center + direction * (radius - 1f),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        val settle = (1f - reveal()) * DIAL_SETTLE_DEGREES
        rotate(fromDegrees() + 180f - settle) {
            val reach = radius * 0.52f
            val stroke = 2.25.dp.toPx()
            drawLine(
                color = color,
                start = center + Offset(0f, reach),
                end = center - Offset(0f, reach),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            val head = Path().apply {
                moveTo(center.x - reach * 0.46f, center.y - reach * 0.44f)
                lineTo(center.x, center.y - reach)
                lineTo(center.x + reach * 0.46f, center.y - reach * 0.44f)
            }
            drawPath(head, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Today's path of the sun. Without [progress] the sun is down and only the path is shown. */
@Composable
fun SunPath(
    progress: Float?,
    color: Color,
    trackColor: Color,
    surface: Color,
    reveal: () -> Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(36.dp)) {
        val inset = 6.dp.toPx()
        val baseline = size.height - 2.dp.toPx()
        val span = size.width - inset * 2f
        val rise = baseline - inset
        fun point(t: Float) = Offset(
            x = inset + span * t,
            y = baseline - rise * sin(PI * t).toFloat(),
        )

        fun arc(until: Float) = Path().apply {
            moveTo(point(0f).x, point(0f).y)
            for (step in 1..ARC_STEPS) {
                val next = point(until * step / ARC_STEPS)
                lineTo(next.x, next.y)
            }
        }

        val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(arc(1f), trackColor, style = stroke)
        drawLine(
            color = trackColor,
            start = Offset(0f, baseline),
            end = Offset(size.width, baseline),
            strokeWidth = 1.dp.toPx(),
        )
        if (progress != null) {
            val current = progress.coerceIn(0f, 1f) * reveal()
            drawPath(arc(current), color, style = stroke)
            drawCircle(surface, 6.5.dp.toPx(), point(current))
            drawCircle(color, 4.5.dp.toPx(), point(current))
        }
    }
}

@Composable
fun MoonDisc(
    phaseAngleDegrees: Double,
    isSouthernHemisphere: Boolean,
    litColor: Color,
    shadowColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val radius = this.size.minDimension / 2f
        drawCircle(shadowColor, radius)
        val isWaxing = phaseAngleDegrees < 180.0
        val litOnRight = isWaxing != isSouthernHemisphere
        drawPath(litMoonPath(center, radius, phaseAngleDegrees, litOnRight), litColor)
        // The rim keeps a bright moon readable on a bright card.
        val rim = 1.dp.toPx()
        drawCircle(shadowColor, radius - rim / 2f, style = Stroke(rim))
    }
}

/** Half a disc on the lit side, plus or minus the half-ellipse of the day-night boundary. */
private fun litMoonPath(
    center: Offset,
    radius: Float,
    phaseAngleDegrees: Double,
    litOnRight: Boolean,
): Path {
    val disc = Rect(center, radius)
    val half = Path().apply {
        addArc(disc, startAngleDegrees = if (litOnRight) -90f else 90f, sweepAngleDegrees = 180f)
        close()
    }
    val terminator = cos(phaseAngleDegrees * PI / 180.0).toFloat()
    val ellipse = Path().apply {
        val halfWidth = radius * abs(terminator)
        addOval(Rect(center.x - halfWidth, disc.top, center.x + halfWidth, disc.bottom))
    }
    val operation = if (terminator > 0f) PathOperation.Difference else PathOperation.Union
    return Path().apply { op(half, ellipse, operation) }
}

private const val DIAL_TICKS = 24
private const val DIAL_SETTLE_DEGREES = 40f
private const val ARC_STEPS = 48
