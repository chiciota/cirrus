package io.github.chiciota.cirrus.ui.radar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.model.RadarFrame
import io.github.chiciota.cirrus.ui.components.PlayPauseIcon
import io.github.chiciota.cirrus.ui.components.PressDepth
import io.github.chiciota.cirrus.ui.components.pressScale
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Time of the image, play button, frame slider and color key. */
@Composable
internal fun RadarControls(
    state: RadarUiState,
    zone: ZoneId,
    hasEchoes: Boolean,
    palette: AtmospherePalette,
    onSelectFrame: (Int) -> Unit,
    onTogglePlayback: () -> Unit,
) {
    val frame = state.selectedFrame
    val time = frame?.let { timeLabel(it, zone) }
    val age = frame?.let { ageLabel(it) }
    val note = when {
        state.hasProblem && state.image == null -> stringResource(R.string.radar_no_images)
        frame == null -> stringResource(R.string.radar_loading)
        state.image == null -> stringResource(R.string.radar_loading_frame)
        !hasEchoes -> stringResource(R.string.radar_no_rain)
        else -> null
    }

    Surface(
        shape = RadarPanelShape,
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PlayButton(
                    isPlaying = state.isPlaying,
                    isEnabled = state.canPlay,
                    palette = palette,
                    onClick = onTogglePlayback,
                )
                Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                    Text(
                        text = listOfNotNull(time, age).joinToString(" · ").ifEmpty { "–" },
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onCardPrimary,
                    )
                    // Always one line, so the panel does not jump while playing.
                    Text(
                        text = note ?: stringResource(R.string.radar_past_only),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onCardSecondary,
                    )
                }
            }
            FrameSlider(
                state = state,
                spokenTime = listOfNotNull(time, age).joinToString(),
                palette = palette,
                onSelectFrame = onSelectFrame,
            )
            RadarLegend(palette)
        }
    }
}

@Composable
private fun PlayButton(
    isPlaying: Boolean,
    isEnabled: Boolean,
    palette: AtmospherePalette,
    onClick: () -> Unit,
) {
    val label = stringResource(if (isPlaying) R.string.radar_pause_cd else R.string.radar_play_cd)
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        enabled = isEnabled,
        shape = CircleShape,
        color = if (isEnabled) palette.accent else palette.onCardSecondary.copy(alpha = 0.16f),
        modifier = Modifier
            .pressScale(interactionSource, PressDepth.BUTTON)
            .size(52.dp)
            .semantics { contentDescription = label },
    ) {
        Box(contentAlignment = Alignment.Center) {
            PlayPauseIcon(
                isPlaying = isPlaying,
                tint = if (isEnabled) palette.onAccent else palette.onCardSecondary,
            )
        }
    }
}

/** One mark per frame: strong when loaded, faint while still on its way. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FrameSlider(
    state: RadarUiState,
    spokenTime: String,
    palette: AtmospherePalette,
    onSelectFrame: (Int) -> Unit,
) {
    val last = (state.frames.size - 1).coerceAtLeast(1)
    val label = stringResource(R.string.radar_slider_cd)
    Slider(
        value = state.selectedIndex.toFloat(),
        onValueChange = { value ->
            val index = value.roundToInt()
            if (index != state.selectedIndex) onSelectFrame(index)
        },
        valueRange = 0f..last.toFloat(),
        steps = (last - 1).coerceAtLeast(0),
        enabled = state.frames.size > 1,
        thumb = {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(24.dp)) {
                Canvas(Modifier.size(width = 6.dp, height = 24.dp)) {
                    drawRoundRect(palette.accent, cornerRadius = CornerRadius(size.width / 2f))
                }
            }
        },
        track = {
            Canvas(modifier = Modifier.fillMaxWidth().height(24.dp)) {
                val count = state.frames.size
                if (count < 2) return@Canvas
                val mark = Size(4.dp.toPx(), 12.dp.toPx())
                repeat(count) { index ->
                    drawRoundRect(
                        color = palette.onCardSecondary,
                        topLeft = Offset(
                            x = size.width * index / (count - 1) - mark.width / 2f,
                            y = (size.height - mark.height) / 2f,
                        ),
                        size = mark,
                        cornerRadius = CornerRadius(mark.width / 2f),
                        alpha = if (state.isLoaded(index)) 0.7f else 0.22f,
                    )
                }
            }
        },
        modifier = Modifier.semantics {
            contentDescription = label
            stateDescription = spokenTime
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RadarLegend(palette: AtmospherePalette) {
    val spoken = stringResource(R.string.radar_legend_cd)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LegendLabel(stringResource(R.string.radar_legend_light), palette)
            ColorBar(RainColors, width = 104.dp)
            LegendLabel(stringResource(R.string.radar_legend_heavy), palette)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ColorBar(SnowColors, width = 36.dp)
            LegendLabel(stringResource(R.string.radar_legend_snow), palette)
        }
    }
}

@Composable
private fun LegendLabel(text: String, palette: AtmospherePalette) {
    Text(text = text, style = MaterialTheme.typography.labelMedium, color = palette.onCardSecondary)
}

@Composable
private fun ColorBar(colors: List<Color>, width: Dp) {
    Canvas(modifier = Modifier.width(width).height(8.dp)) {
        drawRoundRect(
            brush = Brush.horizontalGradient(colors),
            cornerRadius = CornerRadius(size.height / 2f),
        )
    }
}

@Composable
private fun ageLabel(frame: RadarFrame): String {
    var nowSeconds by remember { mutableLongStateOf(System.currentTimeMillis() / 1_000L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(AGE_REFRESH_MS)
            nowSeconds = System.currentTimeMillis() / 1_000L
        }
    }
    val minutes = ((nowSeconds - frame.timeEpochSeconds) / 60L).coerceAtLeast(0L).toInt()
    return when {
        minutes < 60 -> stringResource(R.string.radar_minutes_ago, minutes)
        minutes % 60 == 0 -> stringResource(R.string.radar_full_hours_ago, minutes / 60)
        else -> stringResource(R.string.radar_hours_ago, minutes / 60, minutes % 60)
    }
}

private fun timeLabel(frame: RadarFrame, zone: ZoneId): String =
    TimeFormat.format(Instant.ofEpochSecond(frame.timeEpochSeconds).atZone(zone))

private val TimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
private const val AGE_REFRESH_MS = 20_000L

/** RainViewer's published "Universal Blue" table, at 15, 20, 30, 35, 45, 54 and 60 dBZ. */
private val RainColors = listOf(
    Color(0xFF88DDEE),
    Color(0xFF00A3E0),
    Color(0xFF005588),
    Color(0xFFFFEE00),
    Color(0xFFFF4400),
    Color(0xFF5D0000),
    Color(0xFFFF77FF),
)

/** The snow half of the same table, at 10, 25 and 45 dBZ. */
private val SnowColors = listOf(
    Color(0xFFBFFFFF),
    Color(0xFF5F9FFF),
    Color(0xFF1F5FFF),
)
