package io.github.chiciota.cirrus.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette

// The app's buttons: Material's own, with a soft press under the finger.

@Composable
fun SoftIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    IconButton(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier.pressScale(interactionSource, PressDepth.ICON).size(48.dp),
        content = content,
    )
}

@Composable
fun SoftTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    TextButton(
        onClick = onClick,
        interactionSource = interactionSource,
        contentPadding = contentPadding,
        modifier = modifier.pressScale(interactionSource, PressDepth.BUTTON),
        content = content,
    )
}

/**
 * An action inside a note or a card. Colours belong to the weather in this app, so a line under the
 * text and not a hue tells that it can be tapped.
 */
@Composable
fun InlineAction(
    text: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SoftTextButton(
        onClick = onClick,
        contentPadding = PaddingValues(0.dp),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            textDecoration = TextDecoration.Underline,
            color = color,
        )
    }
}

/** @param isPrimary the one filled button of a screen; the others stay as quiet as a card. */
@Composable
fun SoftButton(
    onClick: () -> Unit,
    isPrimary: Boolean,
    palette: AtmospherePalette,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isPrimary) palette.accent else palette.cardSurface,
            contentColor = if (isPrimary) palette.onAccent else palette.onCardPrimary,
        ),
        interactionSource = interactionSource,
        modifier = modifier
            .pressScale(interactionSource, PressDepth.BUTTON)
            .heightIn(min = 50.dp),
        content = content,
    )
}

/** "Use current location". Its label rolls over to "Locating…" while the phone is looking. */
@Composable
fun LocationButton(
    isLocating: Boolean,
    palette: AtmospherePalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = ButtonDefaults.shape,
) {
    SoftButton(
        onClick = onClick,
        isPrimary = false,
        palette = palette,
        enabled = !isLocating,
        shape = shape,
        modifier = modifier,
    ) {
        LocationPinIcon(tint = palette.accent)
        Spacer(modifier = Modifier.width(8.dp))
        AnimatedContent(
            targetState = isLocating,
            transitionSpec = {
                val enter = slideInVertically(tween(CirrusMotion.FADE_IN_MS, easing = CirrusMotion.EaseOut)) { it } +
                    fadeIn(tween(CirrusMotion.FADE_IN_MS))
                val exit = slideOutVertically(tween(CirrusMotion.FADE_OUT_MS, easing = CirrusMotion.EaseOut)) { -it } +
                    fadeOut(tween(CirrusMotion.FADE_OUT_MS))
                enter togetherWith exit using SizeTransform(clip = false) { _, _ -> snap() }
            },
            contentAlignment = Alignment.Center,
            label = "locationLabel",
        ) { locating ->
            Text(
                text = stringResource(
                    if (locating) R.string.location_locating else R.string.action_use_current_location,
                ),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
