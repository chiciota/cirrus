package io.github.chiciota.cirrus.ui.home

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.ui.components.ChevronRightIcon
import io.github.chiciota.cirrus.ui.components.keptDrawing
import io.github.chiciota.cirrus.ui.components.pressNudge
import io.github.chiciota.cirrus.ui.components.pressScale
import io.github.chiciota.cirrus.ui.components.sharedPanel
import io.github.chiciota.cirrus.ui.radar.RadarPanelShape
import io.github.chiciota.cirrus.ui.radar.radarPanelKey
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette

/**
 * The door to the radar. Its map is drawn from borders that are already in the app and says nothing
 * about rain: nothing is downloaded before the user opens the radar.
 */
@Composable
internal fun RadarEntryCard(
    placeId: Long,
    nearbyBorders: List<FloatArray>,
    palette: AtmospherePalette,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val title = stringResource(R.string.radar_title)
    val note = stringResource(R.string.radar_entry_note)
    Surface(
        onClick = onClick,
        shape = RadarPanelShape,
        color = palette.cardSurface,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interactionSource)
            .sharedPanel(radarPanelKey(placeId), RadarPanelShape)
            .semantics { role = Role.Button },
    ) {
        Box(modifier = Modifier.clearAndSetSemantics { contentDescription = "$title, $note" }) {
            Box(modifier = Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
                AreaSketch(nearbyBorders, palette, Modifier.fillMaxWidth(SKETCH_WIDTH).fillMaxHeight())
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .heightIn(min = 124.dp)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Bottom),
            ) {
                // Part of the text, so it stays next to the last word when the title needs two lines.
                Text(
                    text = buildAnnotatedString {
                        append(title)
                        append(WORD_JOINER)
                        appendInlineContent(CHEVRON)
                    },
                    inlineContent = mapOf(
                        CHEVRON to InlineTextContent(
                            Placeholder(26.sp, 20.sp, PlaceholderVerticalAlign.TextCenter),
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                                ChevronRightIcon(
                                    tint = palette.onCardPrimary,
                                    modifier = Modifier.padding(start = 4.dp).pressNudge(interactionSource),
                                )
                            }
                        },
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.onCardPrimary,
                )
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onCardSecondary,
                )
            }
        }
    }
}

private const val CHEVRON = "chevron"

/** Invisible. Without it the chevron could end up alone on the second line. */
private const val WORD_JOINER = "\u2060"

/** Borders, the place itself and its distance rings. Everything fades away under the text. */
@Composable
private fun AreaSketch(borders: List<FloatArray>, palette: AtmospherePalette, modifier: Modifier) {
    val sketch = Sketch(
        borders = borders,
        land = palette.onCardSecondary,
        rings = palette.chartPrimary,
        place = palette.onCardPrimary,
    )
    Spacer(modifier = modifier.keptDrawing(sketch) { drawSketch(sketch) })
}

private data class Sketch(
    val borders: List<FloatArray>,
    val land: Color,
    val rings: Color,
    val place: Color,
)

private fun DrawScope.drawSketch(sketch: Sketch) {
    val place = Offset(size.width * 0.574f, size.height * 0.5f)
    val pxPerKm = 1.dp.toPx() / KM_PER_DP
    val land = Path().apply {
        sketch.borders.forEach { line ->
            moveTo(place.x + line[0] * pxPerKm, place.y + line[1] * pxPerKm)
            for (i in 2 until line.size step 2) {
                lineTo(place.x + line[i] * pxPerKm, place.y + line[i + 1] * pxPerKm)
            }
        }
    }
    drawPath(land, sketch.land, alpha = 0.55f, style = Stroke(1.dp.toPx(), join = StrokeJoin.Round))
    RingsKm.forEach { km ->
        drawCircle(sketch.rings, km * pxPerKm, place, alpha = 0.6f, style = Stroke(1.25.dp.toPx()))
    }
    drawCircle(sketch.place, 4.5.dp.toPx(), place)
    val fade = Brush.horizontalGradient(0f to Color.Transparent, 0.48f to Color.Black)
    drawRect(fade, blendMode = BlendMode.DstIn)
}

/** The sketch covers this share of the card, on the right. */
private const val SKETCH_WIDTH = 0.54f
private const val KM_PER_DP = 1.1f
private val RingsKm = listOf(25f, 50f)
