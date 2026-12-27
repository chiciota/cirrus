package io.github.chiciota.cirrus.ui.components

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette

private const val GRADIENT_TRANSITION_MS = 1_200

/**
 * Renders the calm 3-stop atmospheric vertical gradient in the GPU draw phase,
 * smoothly interpolating color stops when weather group or time of day changes,
 * and honoring system Reduce Motion (animator duration scale == 0).
 */
@Composable
fun AtmosphericBackdrop(
    palette: AtmospherePalette,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val context = LocalContext.current
    val reduceMotion = remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }

    val colorSpec = if (reduceMotion) {
        snap()
    } else {
        tween<androidx.compose.ui.graphics.Color>(
            durationMillis = GRADIENT_TRANSITION_MS,
            easing = FastOutSlowInEasing,
        )
    }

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
