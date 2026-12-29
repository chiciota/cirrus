package io.github.chiciota.cirrus.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette

private const val CHECK_MS = 240

/**
 * The switch at the end of a row that is itself the touch target, so [interactionSource] is the
 * row's: the thumb grows under the finger anywhere on it. Turning it on draws a check in the thumb.
 */
@Composable
fun CheckSwitch(
    isOn: Boolean,
    interactionSource: MutableInteractionSource,
    palette: AtmospherePalette,
    modifier: Modifier = Modifier,
) {
    // Starts at its target, so a switch that is already on does not play when the screen opens.
    val drawn = animateFloatAsState(
        targetValue = if (isOn) 1f else 0f,
        animationSpec = tween(CHECK_MS, delayMillis = if (isOn) CHECK_MS / 3 else 0, easing = CirrusMotion.EaseOut),
        label = "switchCheck",
    )
    Switch(
        checked = isOn,
        onCheckedChange = null,
        interactionSource = interactionSource,
        thumbContent = if (isOn) {
            { DrawnCheck(progress = { drawn.value }, tint = palette.accent) }
        } else {
            null
        },
        colors = SwitchDefaults.colors(
            checkedThumbColor = palette.onAccent,
            checkedTrackColor = palette.accent,
            uncheckedThumbColor = palette.onCardSecondary,
            uncheckedTrackColor = palette.onCardSecondary.copy(alpha = 0.2f),
            uncheckedBorderColor = Color.Transparent,
        ),
        modifier = modifier,
    )
}

@Composable
private fun DrawnCheck(progress: () -> Float, tint: Color) {
    Spacer(
        modifier = Modifier
            .size(16.dp)
            .drawWithCache {
                val check = Path().apply {
                    moveTo(size.width * 0.20f, size.height * 0.53f)
                    lineTo(size.width * 0.42f, size.height * 0.74f)
                    lineTo(size.width * 0.82f, size.height * 0.28f)
                }
                val measure = PathMeasure().apply { setPath(check, forceClosed = false) }
                val visible = Path()
                val stroke = Stroke(size.width * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                onDrawBehind {
                    visible.rewind()
                    if (measure.getSegment(0f, measure.length * progress(), visible)) {
                        drawPath(visible, tint, style = stroke)
                    }
                }
            },
    )
}
