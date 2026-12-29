package io.github.chiciota.cirrus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.domain.ChartScale
import io.github.chiciota.cirrus.ui.theme.WeatherInks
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

private val SparkHeight = 34.dp

/**
 * Rain for each of the coming hours. A missing hour leaves a gap; a dry hour is a dot on the
 * baseline, so an empty picture always means "dry" and never "broken".
 */
@Composable
fun RainBars(
    values: List<Double?>,
    scaleMax: Double,
    color: Color,
    trackColor: Color,
    reveal: () -> Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (values.isEmpty()) return@Canvas
        val slot = size.width / values.size
        val barWidth = min(slot - 3.dp.toPx(), 10.dp.toPx()).coerceAtLeast(1f)
        val dot = 3.dp.toPx()
        values.forEachIndexed { index, value ->
            if (value == null) return@forEachIndexed
            val x = slot * index + slot / 2f
            if (value <= 0.0) {
                drawCircle(trackColor, dot / 2f, Offset(x, size.height - dot / 2f))
            } else {
                val height = (value / scaleMax).coerceIn(0.0, 1.0).toFloat() * size.height * reveal()
                val drawn = max(height, dot)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x - barWidth / 2f, size.height - drawn),
                    size = Size(barWidth, drawn),
                    cornerRadius = CornerRadius(min(barWidth, drawn) / 2f),
                )
            }
        }
    }
}

/** The coming day as a line. The dot is now, so the direction of time needs no explanation. */
@Composable
fun SparkLine(
    values: List<Double?>,
    scale: ChartScale,
    color: Color,
    nowColor: Color,
    surface: Color,
    reveal: () -> Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(SparkHeight)) {
        if (values.size < 2) return@Canvas
        val inset = 5.dp.toPx()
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
                drawCircle(surface, 5.5.dp.toPx(), Offset(x(0), y(now)))
                drawCircle(nowColor, 4.dp.toPx(), Offset(x(0), y(now)))
            }
        }
    }
}

private val LevelHeight = 14.dp
private val LevelThickness = 6.dp

/** A quiet track that fills up, for a share such as humidity. */
@Composable
fun LevelMeter(
    fraction: Float,
    color: Color,
    trackColor: Color,
    reveal: () -> Float,
    modifier: Modifier = Modifier,
) {
    // As tall as LevelScale, so the two line up when their cards stand side by side.
    Canvas(modifier = modifier.fillMaxWidth().height(LevelHeight)) {
        val thickness = LevelThickness.toPx()
        val corner = CornerRadius(thickness / 2f)
        val start = Offset(0f, (size.height - thickness) / 2f)
        drawRoundRect(trackColor, start, Size(size.width, thickness), corner)
        val width = size.width * fraction.coerceIn(0f, 1f) * reveal()
        drawRoundRect(color, start, Size(max(width, thickness), thickness), corner)
    }
}

/**
 * An official scale with its own colours, one [LevelBand] for each level, and a marker on it. The
 * marker says where the value stands; the text of the card names the level.
 */
@Composable
fun LevelScale(
    bands: List<LevelBand>,
    value: Double,
    markerColor: Color,
    surface: Color,
    reveal: () -> Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(LevelHeight)) {
        val thickness = LevelThickness.toPx()
        val gap = 2.dp.toPx()
        val inset = size.height / 2f
        val end = bands.last().until
        val travel = size.width - inset * 2f
        fun x(level: Double) = inset + travel * (level / end).coerceIn(0.0, 1.0).toFloat()

        var from = 0.0
        bands.forEachIndexed { index, band ->
            val left = if (index == 0) 0f else x(from) + gap / 2f
            val right = if (index == bands.lastIndex) size.width else x(band.until) - gap / 2f
            drawRoundRect(
                color = band.color,
                topLeft = Offset(left, center.y - thickness / 2f),
                size = Size(right - left, thickness),
                cornerRadius = CornerRadius(thickness / 2f),
            )
            from = band.until
        }
        val marker = Offset(inset + (x(value) - inset) * reveal(), center.y)
        drawCircle(surface, size.height / 2f, marker)
        drawCircle(markerColor, size.height / 2f - 2.dp.toPx(), marker)
    }
}

@Immutable
data class LevelBand(val until: Double, val color: Color)

/** The arrow points where the wind is going; [fromDegrees] is where it comes from. */
@Composable
fun WindDial(
    fromDegrees: () -> Float,
    color: Color,
    trackColor: Color,
    reveal: () -> Float,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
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

/**
 * The height of the sun from midnight to midnight, as it really is in this place. The part above
 * the horizon is lit; the sun itself stays on the line at night too, only without its light.
 */
@Composable
fun SunPath(
    altitudesDegrees: List<Double>,
    dayProgress: Float,
    inks: WeatherInks,
    lightColor: Color,
    trackColor: Color,
    surface: Color,
    reveal: () -> Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (altitudesDegrees.size < 2) return@Canvas
        val inset = 8.dp.toPx()
        val highest = max(altitudesDegrees.max(), MIN_SUN_SPAN_DEGREES)
        val lowest = min(altitudesDegrees.min(), -MIN_SUN_SPAN_DEGREES)
        val span = (highest - lowest).toFloat()
        fun x(progress: Float) = inset + (size.width - inset * 2f) * progress
        fun y(altitude: Double) = inset + (size.height - inset * 2f) * ((highest - altitude).toFloat() / span)

        val horizon = y(0.0)
        val curve = Path().apply {
            altitudesDegrees.forEachIndexed { index, altitude ->
                val pointX = x(index / (altitudesDegrees.size - 1f))
                if (index == 0) moveTo(pointX, y(altitude)) else lineTo(pointX, y(altitude))
            }
        }
        val stroke = Stroke(2.25.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        clipRect(right = size.width * reveal()) {
            clipRect(top = horizon) { drawPath(curve, trackColor, style = stroke) }
            clipRect(bottom = horizon) { drawPath(curve, lightColor, style = stroke) }
        }
        drawLine(
            color = trackColor,
            start = Offset(0f, horizon),
            end = Offset(size.width, horizon),
            strokeWidth = 1.dp.toPx(),
        )

        val position = dayProgress.coerceIn(0f, 1f) * (altitudesDegrees.size - 1)
        val before = position.toInt().coerceAtMost(altitudesDegrees.size - 2)
        val altitude = altitudesDegrees[before] +
            (altitudesDegrees[before + 1] - altitudesDegrees[before]) * (position - before)
        val sun = Offset(x(dayProgress.coerceIn(0f, 1f)), y(altitude))
        drawCircle(surface, 8.dp.toPx(), sun)
        if (altitude >= 0.0) {
            drawCircle(inks.sunEdge, 6.dp.toPx(), sun)
            drawCircle(inks.sun, (6f - 1.25f * inks.sunEdge.alpha).dp.toPx(), sun)
        } else {
            drawCircle(trackColor, 5.dp.toPx(), sun, style = Stroke(2.dp.toPx()))
        }
    }
}

/** The moon of tonight: its real phase, a soft edge towards the dark side and its large seas. */
@Composable
fun MoonDisc(
    phaseAngleDegrees: Double,
    isSouthernHemisphere: Boolean,
    inks: WeatherInks,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
) {
    Spacer(
        modifier = modifier.size(size).drawWithCache {
            val radius = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val isWaxing = phaseAngleDegrees < 180.0
            val lit = litMoonPath(center, radius, phaseAngleDegrees, litOnRight = isWaxing != isSouthernHemisphere)
            val glow = Brush.radialGradient(
                0.55f to inks.moonLit,
                1f to lerp(inks.moonLit, inks.moonShadow, 0.22f),
                center = center,
                radius = radius,
            )
            // Seen from the other hemisphere the same face is upside down.
            val side = if (isSouthernHemisphere) -1f else 1f
            val sea = lerp(inks.moonLit, inks.moonShadow, 0.42f)
            val seas = MoonSeas.map { (x, y, share) ->
                val seaCenter = center + Offset(x, y) * (radius * side)
                val seaRadius = radius * share
                Triple(
                    seaCenter,
                    seaRadius,
                    Brush.radialGradient(
                        0.2f to sea.copy(alpha = 0.55f),
                        1f to sea.copy(alpha = 0f),
                        center = seaCenter,
                        radius = seaRadius,
                    ),
                )
            }
            onDrawBehind {
                drawCircle(inks.moonShadow, radius, center)
                drawPath(lit, glow)
                clipPath(lit) {
                    seas.forEach { (seaCenter, seaRadius, brush) -> drawCircle(brush, seaRadius, seaCenter) }
                }
            }
        },
    )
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
private const val MIN_SUN_SPAN_DEGREES = 6.0

/** x, y and radius as shares of the disc: roughly Imbrium, Serenitatis, Tranquillitatis, Nubium. */
private val MoonSeas = listOf(
    Triple(-0.30f, -0.42f, 0.42f),
    Triple(0.20f, -0.34f, 0.28f),
    Triple(0.38f, -0.04f, 0.34f),
    Triple(-0.20f, 0.38f, 0.32f),
    Triple(-0.62f, 0.04f, 0.36f),
)
