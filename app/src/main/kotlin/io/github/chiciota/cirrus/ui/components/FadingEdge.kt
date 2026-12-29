package io.github.chiciota.cirrus.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

private val EdgeHeight = 20.dp
private val EdgeWidth = 36.dp

/**
 * Lets scrolled content dissolve into the sky under the title, where a card would otherwise be cut
 * by an invisible line. The list is redrawn for this only during the first pixels of a scroll.
 */
@Composable
fun Modifier.fadingTopEdge(scrolledPixels: () -> Int): Modifier {
    val edge = with(LocalDensity.current) { EdgeHeight.toPx() }
    val currentPixels by rememberUpdatedState(scrolledPixels)
    val strength = remember(edge) {
        derivedStateOf { (currentPixels() / edge).coerceIn(0f, 1f) }
    }
    return this
        .graphicsLayer {
            compositingStrategy =
                if (strength.value > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        }
        .drawWithContent {
            drawContent()
            if (strength.value > 0f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 1f - strength.value),
                        1f to Color.Black,
                        endY = edge,
                    ),
                    size = Size(size.width, edge),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
}

fun LazyListState.scrolledPixels(): Int =
    if (firstVisibleItemIndex > 0) Int.MAX_VALUE else firstVisibleItemScrollOffset

/** The same for a row that scrolls sideways. A faded edge also says that there is more behind it. */
@Composable
fun Modifier.fadingSideEdges(state: LazyListState): Modifier {
    val edge = with(LocalDensity.current) { EdgeWidth.toPx() }
    val start = remember(state, edge) {
        derivedStateOf { (state.scrolledPixels() / edge).coerceIn(0f, 1f) }
    }
    val end = remember(state, edge) { derivedStateOf { (state.pixelsLeft() / edge).coerceIn(0f, 1f) } }
    return this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val share = edge / size.width
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to Color.Black.copy(alpha = 1f - start.value),
                    share to Color.Black,
                    1f - share to Color.Black,
                    1f to Color.Black.copy(alpha = 1f - end.value),
                ),
                blendMode = BlendMode.DstIn,
            )
        }
}

private fun LazyListState.pixelsLeft(): Int {
    val last = layoutInfo.visibleItemsInfo.lastOrNull() ?: return 0
    if (last.index < layoutInfo.totalItemsCount - 1) return Int.MAX_VALUE
    val contentEnd = last.offset + last.size + layoutInfo.afterContentPadding
    return (contentEnd - layoutInfo.viewportEndOffset).coerceAtLeast(0)
}
