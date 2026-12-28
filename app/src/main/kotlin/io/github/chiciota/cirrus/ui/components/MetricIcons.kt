package io.github.chiciota.cirrus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.domain.model.MetricKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Decorative line icons for the detail cards, drawn on a 24-unit grid like the weather icons. */
@Composable
fun MetricIcon(
    kind: MetricKind,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val pen = IconPen(this, tint)
        when (kind) {
            MetricKind.TEMPERATURE -> pen.thermometer()
            MetricKind.PRECIPITATION -> pen.drop(centerX = 12f, top = 3f, bottom = 21f, halfWidth = 6.5f)
            MetricKind.WIND -> pen.wind()
            MetricKind.UV -> pen.sun()
            MetricKind.AIR_QUALITY -> pen.leaf()
            MetricKind.HUMIDITY -> pen.humidity()
            MetricKind.PRESSURE -> pen.gauge()
            MetricKind.VISIBILITY -> pen.eye()
            MetricKind.POLLEN -> pen.flower()
            MetricKind.SUN -> pen.sunrise()
            MetricKind.MOON -> pen.moon()
        }
    }
}

@Composable
fun ChevronRightIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        IconPen(this, tint).path {
            moveTo(9f, 5f)
            lineTo(16f, 12f)
            lineTo(9f, 19f)
        }
    }
}

private class IconPen(private val scope: DrawScope, private val color: Color) {
    private val unit = scope.size.minDimension / GRID
    private val stroke = Stroke(
        width = STROKE_WIDTH * unit,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
    )

    /** Builds a path in grid units; it is scaled to the canvas before drawing. */
    fun path(build: Path.() -> Unit) {
        val path = Path().apply(build)
        path.transform(Matrix().apply { scale(unit, unit) })
        scope.drawPath(path, color, style = stroke)
    }

    private fun line(x1: Float, y1: Float, x2: Float, y2: Float) = scope.drawLine(
        color = color,
        start = Offset(x1 * unit, y1 * unit),
        end = Offset(x2 * unit, y2 * unit),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
    )

    private fun circle(x: Float, y: Float, radius: Float) =
        scope.drawCircle(color, radius * unit, Offset(x * unit, y * unit), style = stroke)

    private fun dot(x: Float, y: Float, radius: Float) =
        scope.drawCircle(color, radius * unit, Offset(x * unit, y * unit))

    private fun arc(x: Float, y: Float, radius: Float, start: Float, sweep: Float) = scope.drawArc(
        color = color,
        startAngle = start,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = Offset((x - radius) * unit, (y - radius) * unit),
        size = Size(radius * 2f * unit, radius * 2f * unit),
        style = stroke,
    )

    fun drop(centerX: Float, top: Float, bottom: Float, halfWidth: Float) = path {
        val belly = bottom - halfWidth
        moveTo(centerX, top)
        cubicTo(
            centerX + halfWidth * 0.55f, top + (belly - top) * 0.45f,
            centerX + halfWidth, belly - halfWidth * 0.55f,
            centerX + halfWidth, belly,
        )
        cubicTo(
            centerX + halfWidth, bottom - halfWidth * 0.45f,
            centerX + halfWidth * 0.55f, bottom,
            centerX, bottom,
        )
        cubicTo(
            centerX - halfWidth * 0.55f, bottom,
            centerX - halfWidth, bottom - halfWidth * 0.45f,
            centerX - halfWidth, belly,
        )
        cubicTo(
            centerX - halfWidth, belly - halfWidth * 0.55f,
            centerX - halfWidth * 0.55f, top + (belly - top) * 0.45f,
            centerX, top,
        )
        close()
    }

    fun thermometer() {
        path {
            moveTo(9f, 13.5f)
            lineTo(9f, 6f)
            cubicTo(9f, 2f, 15f, 2f, 15f, 6f)
            lineTo(15f, 13.5f)
        }
        arc(12f, 17f, 4.6f, -50f, 280f)
        dot(12f, 17f, 1.7f)
        line(12f, 9f, 12f, 15f)
    }

    fun wind() {
        path {
            moveTo(3f, 9f)
            lineTo(13.5f, 9f)
            cubicTo(18f, 9f, 18f, 3.5f, 14.2f, 3.5f)
            cubicTo(13f, 3.5f, 12f, 4.2f, 11.8f, 5.2f)
        }
        path {
            moveTo(3f, 13.5f)
            lineTo(18f, 13.5f)
            cubicTo(22.5f, 13.5f, 22.5f, 19.8f, 18.2f, 19.8f)
            cubicTo(16.8f, 19.8f, 15.8f, 19f, 15.6f, 18f)
        }
        line(3f, 18f, 11.5f, 18f)
    }

    fun sun() {
        circle(12f, 12f, 4.2f)
        repeat(8) { index ->
            val angle = index * (PI / 4.0)
            val dx = cos(angle).toFloat()
            val dy = sin(angle).toFloat()
            line(12f + dx * 7.4f, 12f + dy * 7.4f, 12f + dx * 9.4f, 12f + dy * 9.4f)
        }
    }

    fun leaf() {
        path {
            moveTo(20f, 4f)
            cubicTo(9f, 4f, 4f, 8.5f, 5.2f, 18f)
            cubicTo(14.5f, 19.5f, 20f, 14.5f, 20f, 4f)
            close()
        }
        path {
            moveTo(3.5f, 20.5f)
            cubicTo(6f, 15.5f, 9.5f, 12f, 14f, 10f)
        }
    }

    fun humidity() {
        drop(centerX = 9f, top = 3.5f, bottom = 18f, halfWidth = 5.4f)
        drop(centerX = 18f, top = 12.5f, bottom = 21f, halfWidth = 3.2f)
    }

    fun gauge() {
        arc(12f, 13f, 9f, 150f, 240f)
        line(12f, 13f, 16f, 8.5f)
        dot(12f, 13f, 1.5f)
    }

    fun eye() {
        path {
            moveTo(2.5f, 12f)
            cubicTo(6.5f, 4.5f, 17.5f, 4.5f, 21.5f, 12f)
            cubicTo(17.5f, 19.5f, 6.5f, 19.5f, 2.5f, 12f)
            close()
        }
        circle(12f, 12f, 3f)
    }

    fun flower() {
        repeat(5) { index ->
            val angle = -PI / 2 + index * (2 * PI / 5)
            circle(12f + (cos(angle) * 5.6).toFloat(), 12f + (sin(angle) * 5.6).toFloat(), 3.3f)
        }
        dot(12f, 12f, 1.7f)
    }

    fun sunrise() {
        arc(12f, 16f, 4.6f, 180f, 180f)
        line(3f, 16f, 21f, 16f)
        line(8f, 20f, 16f, 20f)
        line(12f, 4.5f, 12f, 7f)
        line(4.6f, 9f, 6.2f, 10.6f)
        line(19.4f, 9f, 17.8f, 10.6f)
    }

    fun moon() = path {
        moveTo(20f, 14.5f)
        cubicTo(13f, 17.5f, 6.5f, 11f, 9.5f, 4f)
        cubicTo(0.5f, 7f, 2f, 20.5f, 12f, 20.8f)
        cubicTo(16f, 20.8f, 19f, 18.2f, 20f, 14.5f)
        close()
    }

    private companion object {
        const val GRID = 24f
        const val STROKE_WIDTH = 1.9f
    }
}
