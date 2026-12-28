package io.github.chiciota.cirrus.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette

private const val GRADIENT_TRANSITION_MS = 1_200

/**
 * Renders the calm 3-stop atmospheric vertical gradient in the GPU draw phase,
 * smoothly interpolating color stops when weather group or time of day changes,
 * It sits behind the whole app, so the sky stays still while screens change in front of it.
 * With system animations turned off, Compose applies the new colors at once.
 */
@Composable
fun AtmosphericBackdrop(
    palette: AtmospherePalette,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colorSpec = tween<Color>(
        durationMillis = GRADIENT_TRANSITION_MS,
        easing = FastOutSlowInEasing,
    )

    val topColor by animateColorAsState(
        targetValue = palette.top,
        animationSpec = colorSpec,
        label = "atmosphereTop",
    )
    val middleColor by animateColorAsState(
        targetValue = palette.middle,
        animationSpec = colorSpec,
        label = "atmosphereMiddle",
    )
    val bottomColor by animateColorAsState(
        targetValue = palette.bottom,
        animationSpec = colorSpec,
        label = "atmosphereBottom",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to topColor,
                        0.52f to middleColor,
                        1.0f to bottomColor,
                    ),
                )
            },
        content = content,
    )
}
