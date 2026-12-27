package io.github.chiciota.cirrus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PlacesListIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeWidth = w * 0.095f
        listOf(0.28f, 0.50f, 0.72f).forEach { y ->
            drawLine(
                color = tint,
                start = Offset(w * 0.16f, h * y),
                end = Offset(w * 0.84f, h * y),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun SettingsGearIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width * 0.5f
        val cy = this.size.height * 0.5f
        val stroke = Stroke(width = this.size.minDimension * 0.09f, cap = StrokeCap.Round)
        drawCircle(color = tint, radius = this.size.minDimension * 0.15f, center = Offset(cx, cy), style = stroke)
        drawCircle(color = tint, radius = this.size.minDimension * 0.30f, center = Offset(cx, cy), style = stroke)
        val inner = this.size.minDimension * 0.32f
        val outer = this.size.minDimension * 0.43f
        for (i in 0 until 8) {
            val angle = i * (PI / 4.0)
            drawLine(
                color = tint,
                start = Offset(cx + (cos(angle) * inner).toFloat(), cy + (sin(angle) * inner).toFloat()),
                end = Offset(cx + (cos(angle) * outer).toFloat(), cy + (sin(angle) * outer).toFloat()),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun BackArrowIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(
            color = tint,
            start = Offset(w * 0.80f, h * 0.50f),
            end = Offset(w * 0.22f, h * 0.50f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        val chevron = Path().apply {
            moveTo(w * 0.46f, h * 0.24f)
            lineTo(w * 0.20f, h * 0.50f)
            lineTo(w * 0.46f, h * 0.76f)
        }
        drawPath(chevron, color = tint, style = stroke)
    }
}

@Composable
fun LocationPinIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.88f)
            cubicTo(w * 0.22f, h * 0.62f, w * 0.20f, h * 0.36f, w * 0.32f, h * 0.22f)
            cubicTo(w * 0.42f, h * 0.10f, w * 0.58f, h * 0.10f, w * 0.68f, h * 0.22f)
            cubicTo(w * 0.80f, h * 0.36f, w * 0.78f, h * 0.62f, w * 0.50f, h * 0.88f)
            close()
        }
        drawPath(path, color = tint, style = stroke)
        drawCircle(color = tint, radius = w * 0.10f, center = Offset(w * 0.50f, h * 0.38f))
    }
}

@Composable
fun ChevronUpIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(w * 0.24f, h * 0.62f)
            lineTo(w * 0.50f, h * 0.36f)
            lineTo(w * 0.76f, h * 0.62f)
        }
        drawPath(path, color = tint, style = stroke)
    }
}

@Composable
fun ChevronDownIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(w * 0.24f, h * 0.38f)
            lineTo(w * 0.50f, h * 0.64f)
            lineTo(w * 0.76f, h * 0.38f)
        }
        drawPath(path, color = tint, style = stroke)
    }
}

@Composable
fun DeleteIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(tint, Offset(w * 0.28f, h * 0.28f), Offset(w * 0.72f, h * 0.72f), stroke.width, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.72f, h * 0.28f), Offset(w * 0.28f, h * 0.72f), stroke.width, StrokeCap.Round)
    }
}
