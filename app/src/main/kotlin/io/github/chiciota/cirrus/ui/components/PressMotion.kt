package io.github.chiciota.cirrus.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** How far a surface gives way under the finger: the smaller it is, the more it has to show. */
object PressDepth {
    const val CARD = 0.97f
    const val BUTTON = 0.95f
    const val ICON = 0.86f
}

/** The surface sinks a little under the finger and springs back when it is let go. */
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = PressDepth.CARD,
): Modifier = this then PressMotionElement(interactionSource, pressedScale, nudge = 0.dp)

/** An arrow that leans towards the screen it opens while its row is pressed. */
fun Modifier.pressNudge(interactionSource: InteractionSource): Modifier =
    this then PressMotionElement(interactionSource, pressedScale = 1f, nudge = 5.dp)

private data class PressMotionElement(
    val interactionSource: InteractionSource,
    val pressedScale: Float,
    val nudge: Dp,
) : ModifierNodeElement<PressMotionNode>() {
    override fun create() = PressMotionNode(interactionSource, pressedScale, nudge)

    override fun update(node: PressMotionNode) {
        node.pressedScale = pressedScale
        node.nudge = nudge
        node.follow(interactionSource)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "pressMotion"
    }
}

/**
 * Moves only the drawn layer: a press never recomposes, measures or redraws the content. A quick tap
 * still plays the whole way down before coming back, otherwise it would be too short to see.
 */
private class PressMotionNode(
    private var interactionSource: InteractionSource,
    var pressedScale: Float,
    var nudge: Dp,
) : Modifier.Node(), LayoutModifierNode {
    private val depth = Animatable(0f)
    private var following: Job? = null

    override fun onAttach() = start()

    fun follow(source: InteractionSource) {
        if (source == interactionSource) return
        interactionSource = source
        if (isAttached) start()
    }

    private fun start() {
        following?.cancel()
        following = coroutineScope.launch {
            depth.snapTo(0f)
            interactionSource.interactions.collectLatest { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> depth.animateTo(1f, PressIn)
                    is PressInteraction.Release -> {
                        if (depth.value < 1f) depth.animateTo(1f, PressIn)
                        depth.animateTo(0f, PressOut)
                    }
                    is PressInteraction.Cancel -> depth.animateTo(0f, PressOut)
                }
            }
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val scale = 1f - (1f - pressedScale) * depth.value
                scaleX = scale
                scaleY = scale
                translationX = nudge.toPx() * depth.value
            }
        }
    }
}

private val PressIn = tween<Float>(durationMillis = 80, easing = CirrusMotion.EaseOut)
private val PressOut = spring<Float>(dampingRatio = 0.6f, stiffness = 500f)
