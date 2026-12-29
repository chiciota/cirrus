package io.github.chiciota.cirrus.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import kotlin.math.hypot
import kotlin.math.max

private val ChipShape = RoundedCornerShape(8.dp)
private const val FILL_MS = 320
private const val EMPTY_MS = 200

/**
 * One of a few equal choices. The colour spreads from the finger and draws back when another choice
 * is made. As in [RangeToggle], the label exists twice, so it stays readable on both sides of the
 * moving edge.
 */
@Composable
fun ChoiceChip(
    text: String,
    isSelected: Boolean,
    palette: AtmospherePalette,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    var touched by remember { mutableStateOf<Offset?>(null) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { if (it is PressInteraction.Press) touched = it.pressPosition }
    }
    val fill = animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = tween(if (isSelected) FILL_MS else EMPTY_MS, easing = CirrusMotion.EaseOut),
        label = "chipFill",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .pressScale(interactionSource, PressDepth.BUTTON)
            .heightIn(min = 48.dp)
            .clip(ChipShape)
            .border(1.dp, if (isSelected || isFocused) palette.accent else palette.cardBorder, ChipShape)
            .selectable(
                selected = isSelected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onSelect,
            ),
    ) {
        ChipLabel(text, palette.onCardPrimary)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .matchParentSize()
                .clearAndSetSemantics {}
                .drawWithCache {
                    val spot = Path()
                    onDrawWithContent {
                        val progress = fill.value
                        if (progress > 0f) {
                            val center = touched ?: Offset(size.width / 2f, size.height / 2f)
                            val reach = hypot(
                                max(center.x, size.width - center.x),
                                max(center.y, size.height - center.y),
                            )
                            spot.rewind()
                            spot.addOval(Rect(center, reach * progress))
                            drawPath(spot, palette.accent)
                            clipPath(spot) { this@onDrawWithContent.drawContent() }
                        }
                    }
                },
        ) {
            ChipLabel(text, palette.onAccent)
        }
    }
}

@Composable
private fun ChipLabel(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = color,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    )
}
