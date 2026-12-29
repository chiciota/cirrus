package io.github.chiciota.cirrus.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.ui.theme.ThermalScale

/** A day's span of temperature on the scale of the whole list. [now] adds a dot for this moment. */
@Composable
fun TemperatureRangeBar(
    dayMin: Double?,
    dayMax: Double?,
    weekMin: Double,
    weekMax: Double,
    now: Double?,
    palette: AtmospherePalette,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier.drawWithCache {
            val thickness = 5.dp.toPx()
            val dot = 4.dp.toPx()
            val inset = dot + 1.dp.toPx()
            val middle = size.height / 2f
            val span = (weekMax - weekMin).coerceAtLeast(1.0)
            fun x(celsius: Double) =
                inset + (size.width - inset * 2f) * ((celsius - weekMin) / span).toFloat().coerceIn(0f, 1f)

            val start = dayMin?.let(::x)
            val end = dayMax?.let(::x)
            val brush = if (start != null && end != null && end > start) {
                Brush.horizontalGradient(
                    *ThermalScale.stopsBetween(dayMin, dayMax, palette.weather),
                    startX = start,
                    endX = end,
                )
            } else {
                null
            }
            onDrawBehind {
                drawLine(
                    color = palette.hairline,
                    start = Offset(inset, middle),
                    end = Offset(size.width - inset, middle),
                    strokeWidth = thickness,
                    cap = StrokeCap.Round,
                )
                if (start != null && end != null) {
                    if (brush != null) {
                        drawLine(brush, Offset(start, middle), Offset(end, middle), thickness, StrokeCap.Round)
                    } else {
                        drawCircle(ThermalScale.colorAt(dayMax, palette.weather), thickness / 2f, Offset(end, middle))
                    }
                }
                if (now != null) {
                    drawCircle(palette.middle, dot + 1.5.dp.toPx(), Offset(x(now), middle))
                    drawCircle(palette.onBackdropPrimary, dot, Offset(x(now), middle))
                }
            }
        },
    )
}
