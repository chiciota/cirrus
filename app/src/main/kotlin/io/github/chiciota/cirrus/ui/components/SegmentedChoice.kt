package io.github.chiciota.cirrus.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette

// 48dp touch height, 40dp visible track, 3dp inset around the pill.
private val TrackInset = 4.dp
private val PillInset = 3.dp
private const val TRACK_ALPHA = 0.12f

/**
 * Two or more equal choices with a pill that glides to the selected one. The labels exist twice:
 * the pill carries its own copy, so text changes colour exactly at the pill's edge and stays
 * readable at every moment of the move.
 *
 * All segments are equally wide. Give it `width(IntrinsicSize.Max)` to be only as wide as its
 * longest label needs.
 */
@Composable
fun SegmentedChoice(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    palette: AtmospherePalette,
    modifier: Modifier = Modifier,
) {
    val position = animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "rangePill",
    )
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .drawBehind {
                    val trackHeight = size.height - TrackInset.toPx() * 2f
                    drawRoundRect(
                        color = palette.onCardSecondary,
                        topLeft = Offset(0f, TrackInset.toPx()),
                        size = Size(size.width, trackHeight),
                        cornerRadius = CornerRadius(trackHeight / 2f),
                        alpha = TRACK_ALPHA,
                    )
                },
        ) {
            options.forEachIndexed { index, label ->
                ToggleLabel(
                    text = label,
                    color = palette.onCardSecondary,
                    modifier = Modifier
                        .weight(1f)
                        .selectable(
                            selected = index == selectedIndex,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.RadioButton,
                            onClick = { onSelect(index) },
                        ),
                )
            }
        }
        Row(
            modifier = Modifier
                .matchParentSize()
                .clearAndSetSemantics {}
                .drawWithCache {
                    val pill = Path()
                    val slotWidth = size.width / options.size
                    val top = TrackInset.toPx() + PillInset.toPx()
                    val bottom = size.height - top
                    val radius = CornerRadius((bottom - top) / 2f)
                    onDrawWithContent {
                        val left = slotWidth * position.value + PillInset.toPx()
                        val right = left + slotWidth - PillInset.toPx() * 2f
                        pill.rewind()
                        pill.addRoundRect(RoundRect(left, top, right, bottom, radius))
                        drawPath(pill, palette.accent)
                        clipPath(pill) { this@onDrawWithContent.drawContent() }
                    }
                },
        ) {
            options.forEach { label ->
                ToggleLabel(text = label, color = palette.onAccent, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ToggleLabel(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(contentAlignment = Alignment.Center, modifier = modifier.heightIn(min = 48.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = color,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}
