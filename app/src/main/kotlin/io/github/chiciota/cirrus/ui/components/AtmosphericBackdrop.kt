package io.github.chiciota.cirrus.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalIsDarkTheme

private const val GRADIENT_TRANSITION_MS = 1_200

/**
 * Renders the calm 3-stop atmospheric vertical gradient in the GPU draw phase,
 * smoothly interpolating color stops when weather group or time of day changes.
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

    // Cards and text take a new theme at once. A sky still on its way from the old one would leave
    // light text on a light sky, so the theme starts it afresh; only weather and time of day glide.
    val (topColor, middleColor, bottomColor) = key(LocalIsDarkTheme.current) {
        Triple(
            animateColorAsState(palette.top, colorSpec, label = "atmosphereTop"),
            animateColorAsState(palette.middle, colorSpec, label = "atmosphereMiddle"),
            animateColorAsState(palette.bottom, colorSpec, label = "atmosphereBottom"),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to topColor.value,
                        0.52f to middleColor.value,
                        1.0f to bottomColor.value,
                    ),
                )
            },
        content = content,
    )
}
