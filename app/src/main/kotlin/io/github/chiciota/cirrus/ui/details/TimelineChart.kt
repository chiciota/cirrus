package io.github.chiciota.cirrus.ui.details

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.domain.model.ChartForm
import io.github.chiciota.cirrus.ui.components.LevelBand
import io.github.chiciota.cirrus.ui.components.WeatherFormatter
import io.github.chiciota.cirrus.ui.components.knownRuns
import io.github.chiciota.cirrus.ui.components.smoothPaths
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * One chart over a timeline of hours or days.
 *
 * Touch: tap or drag sideways to pick a slot; vertical drags still scroll the page. TalkBack: the
 * chart behaves like a slider, so every single value can be reached and is read out through
 * [selectedDescription].
 */
@Composable
fun TimelineChart(
    panel: ChartPanelUi,
    slotLabels: List<String>,
    tickLabels: AxisLabels,
    palette: AtmospherePalette,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    reveal: () -> Float,
    description: String,
    selectedDescription: String,
    modifier: Modifier = Modifier,
    height: Dp = 184.dp,
    valueInk: ValueInk? = null,
) {
    val measurer = rememberTextMeasurer(cacheSize = 48)
    val labelStyle = axisLabelStyle(palette)
    val slotCount = slotLabels.size
    val currentOnSelect by rememberUpdatedState(onSelect)

    val tickLayouts = tickLabels.layouts
    val gutter = tickLabels.gutter

    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clearAndSetSemantics {
                contentDescription = description
                stateDescription = selectedDescription
                if (slotCount > 1) {
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = selectedIndex.toFloat(),
                        range = 0f..(slotCount - 1).toFloat(),
                        steps = max(slotCount - 2, 0),
                    )
                    setProgress { target ->
                        currentOnSelect(target.roundToInt().coerceIn(0, slotCount - 1))
                        true
                    }
                }
            }
            .pointerInput(slotCount, gutter) {
                fun slotAt(x: Float): Int {
                    val slotWidth = (size.width - gutter) / slotCount
                    return ((x - gutter) / slotWidth).toInt().coerceIn(0, slotCount - 1)
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                        change.consume()
                        currentOnSelect(slotAt(change.position.x))
                    }
                    if (drag != null) {
                        horizontalDrag(drag.id) { change ->
                            change.consume()
                            currentOnSelect(slotAt(change.position.x))
                        }
                    } else if (currentEvent.changes.none { it.pressed || it.isConsumed }) {
                        currentOnSelect(slotAt(down.position.x))
                    }
                }
            }
            .drawWithCache {
                val slotLayouts = slotLabels.map { measurer.measure(it, labelStyle, maxLines = 1) }
                val labelHeight = slotLayouts.maxOf { it.size.height }
                val tickHeight = tickLayouts.first().second.size.height
                val plot = Rect(
                    left = gutter,
                    top = tickHeight / 2f,
                    right = size.width,
                    bottom = size.height - labelHeight - 8.dp.toPx(),
                )
                val geometry = Geometry(panel, plot, slotCount)
                val tickStep = tickStep(tickLayouts, plot.height)
                val labelStep = labelStep(slotLayouts, geometry.slotWidth, 10.dp.toPx())
                val linePaths = if (panel.form == ChartForm.LINE) {
                    panel.series.map { smoothPaths(it.values, geometry::x, geometry::y) }
                } else {
                    emptyList()
                }
                val areaPaths = if (panel.isZeroBased && panel.series.size == 1) {
                    linePaths.flatten().zip(knownRuns(panel.series.first().values)) { path, run ->
                        geometry.closeToBaseline(path, run)
                    }
                } else {
                    emptyList()
                }
                val thermalBrush = (valueInk as? ValueInk.Gradient)?.let(geometry::brushOf)
                val surface = palette.cardSurface.compositeOver(palette.middle)
                val gridColor = palette.onCardSecondary.copy(alpha = 0.16f)
                val baselineColor = palette.onCardSecondary.copy(alpha = 0.42f)

                onDrawBehind {
                    drawSelectionBand(geometry, selectedIndex, palette.onCardPrimary)
                    for (index in tickLayouts.indices step tickStep) {
                        val (tick, layout) = tickLayouts[index]
                        val y = geometry.y(tick)
                        drawLine(
                            color = if (panel.isZeroBased && tick == 0.0) baselineColor else gridColor,
                            start = Offset(plot.left, y),
                            end = Offset(plot.right, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                        drawText(
                            layout,
                            topLeft = Offset(
                                x = gutter - AxisGap.toPx() - layout.size.width,
                                y = y - layout.size.height / 2f,
                            ),
                        )
                    }

                    val progress = reveal()
                    when (panel.form) {
                        ChartForm.LINE -> clipRect(right = plot.left + plot.width * progress) {
                            areaPaths.forEach { path ->
                                clipRect(bottom = geometry.y(geometry.baseline)) {
                                    drawPath(path, palette.chartPrimary, alpha = 0.12f)
                                }
                            }
                            drawLines(linePaths, panel.series, geometry, palette)
                        }

                        ChartForm.BARS -> drawBars(panel.series.first(), geometry, progress) { index, value ->
                            val level = (valueInk as? ValueInk.Levels)?.colorOf(value)
                            if (index == selectedIndex) palette.accent else level ?: palette.chartPrimary
                        }

                        ChartForm.RANGE -> drawRanges(panel.series.first(), geometry, progress) { index ->
                            thermalBrush
                                ?: SolidColor(if (index == selectedIndex) palette.accent else palette.chartPrimary)
                        }
                    }
                    if (panel.form == ChartForm.LINE) {
                        drawSelectedDots(panel.series, geometry, palette, surface, selectedIndex, progress)
                    }

                    for (index in slotLayouts.indices step labelStep) {
                        val layout = slotLayouts[index]
                        val left = (geometry.x(index) - layout.size.width / 2f)
                            .coerceIn(0f, max(0f, size.width - layout.size.width))
                        drawText(layout, topLeft = Offset(left, size.height - layout.size.height))
                    }
                }
            },
    )
}

/** Colours of a chart whose values mean something by themselves, in the units of that chart. */
sealed interface ValueInk {
    /** Every height of the chart has its own colour; the stops go from low to high values. */
    data class Gradient(val stops: List<Pair<Double, Color>>) : ValueInk

    data class Levels(val bands: List<LevelBand>) : ValueInk {
        fun colorOf(value: Double): Color = (bands.firstOrNull { value < it.until } ?: bands.last()).color
    }
}

private class Geometry(
    private val panel: ChartPanelUi,
    val plot: Rect,
    slotCount: Int,
) {
    val slotWidth = plot.width / slotCount
    val baseline = max(panel.scale.min, min(0.0, panel.scale.max))

    fun x(index: Int): Float = plot.left + slotWidth * (index + 0.5f)

    fun y(value: Double): Float = plot.bottom - plot.height * panel.scale.fraction(value)

    /** Covers the whole plot, so the same value has the same colour in every bar. */
    fun brushOf(ink: ValueInk.Gradient): Brush {
        val pxPerUnit = plot.height / (panel.scale.max - panel.scale.min)
        val low = ink.stops.first().first
        val high = ink.stops.last().first
        return Brush.verticalGradient(
            colorStops = ink.stops.asReversed()
                .map { (value, color) -> ((high - value) / (high - low)).toFloat() to color }
                .toTypedArray(),
            startY = (plot.top - (high - panel.scale.max) * pxPerUnit).toFloat(),
            endY = (plot.bottom + (panel.scale.min - low) * pxPerUnit).toFloat(),
        )
    }

    fun closeToBaseline(line: Path, run: IntRange): Path = Path().apply {
        addPath(line)
        lineTo(x(run.last), y(baseline))
        lineTo(x(run.first), y(baseline))
        close()
    }
}

private fun colorFor(seriesIndex: Int, palette: AtmospherePalette): Color =
    if (seriesIndex == 0) palette.chartPrimary else palette.chartSecondary

/** Tick labels of one panel plus the gutter it shares with its neighbours. */
class AxisLabels(
    val layouts: List<Pair<Double, TextLayoutResult>>,
    val gutter: Float,
)

/**
 * Measures the value axes of all stacked panels together. They get the same gutter, so an hour sits
 * at the same horizontal position in every chart.
 */
@Composable
fun rememberAxisLabels(
    panels: List<ChartPanelUi>,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
): List<AxisLabels> {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val style = axisLabelStyle(palette)
    return remember(panels, formatter, style, density) {
        val layouts = panels.map { panel ->
            panel.scale.ticks.map { tick ->
                val label = formatter.axis(panel.series.first().id, tick, panel.scale.step)
                tick to measurer.measure(label, style)
            }
        }
        val widest = layouts.flatten().maxOfOrNull { it.second.size.width } ?: 0
        val gutter = widest + with(density) { AxisGap.toPx() }
        layouts.map { AxisLabels(it, gutter) }
    }
}

@Composable
private fun axisLabelStyle(palette: AtmospherePalette): TextStyle =
    MaterialTheme.typography.labelSmall.copy(color = palette.onCardSecondary)

/** Skips ticks evenly when large text would make neighbouring labels touch. */
private fun tickStep(ticks: List<Pair<Double, TextLayoutResult>>, plotHeight: Float): Int {
    val intervals = ticks.size - 1
    val needed = ticks.first().second.size.height * MIN_TICK_SPACING
    return (1..intervals).firstOrNull { intervals % it == 0 && plotHeight / intervals * it >= needed }
        ?: intervals.coerceAtLeast(1)
}

private fun labelStep(labels: List<TextLayoutResult>, slotWidth: Float, gap: Float): Int {
    val needed = labels.maxOf { it.size.width } + gap
    return LABEL_STEPS.firstOrNull { it * slotWidth >= needed } ?: labels.size.coerceAtLeast(1)
}

private fun DrawScope.drawSelectionBand(geometry: Geometry, index: Int, ink: Color) {
    val width = max(geometry.slotWidth, 10.dp.toPx())
    drawRoundRect(
        color = ink,
        topLeft = Offset(geometry.x(index) - width / 2f, 0f),
        size = Size(width, geometry.plot.bottom),
        cornerRadius = CornerRadius(min(width / 2f, 8.dp.toPx())),
        alpha = 0.10f,
    )
}

private fun DrawScope.drawLines(
    paths: List<List<Path>>,
    series: List<ChartSeriesUi>,
    geometry: Geometry,
    palette: AtmospherePalette,
) {
    val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    // The first series is the headline measure, so it is drawn last and stays on top.
    for (seriesIndex in series.indices.reversed()) {
        val color = colorFor(seriesIndex, palette)
        paths[seriesIndex].forEach { drawPath(it, color, style = stroke) }
        // Days are separate values, not a flow, so each one gets a dot. So does a lone hour.
        val values = series[seriesIndex].values
        values.forEachIndexed { index, value ->
            if (value == null) return@forEachIndexed
            val isLone = values.getOrNull(index - 1) == null && values.getOrNull(index + 1) == null
            if (isLone || values.size <= MAX_DOTTED_SLOTS) {
                drawCircle(color, 3.dp.toPx(), Offset(geometry.x(index), geometry.y(value)))
            }
        }
    }
}

private fun DrawScope.drawSelectedDots(
    series: List<ChartSeriesUi>,
    geometry: Geometry,
    palette: AtmospherePalette,
    surface: Color,
    selectedIndex: Int,
    progress: Float,
) {
    for (seriesIndex in series.indices.reversed()) {
        val value = series[seriesIndex].values.getOrNull(selectedIndex) ?: continue
        val center = Offset(geometry.x(selectedIndex), geometry.y(value))
        drawCircle(surface, 7.dp.toPx() * progress, center)
        drawCircle(colorFor(seriesIndex, palette), 5.dp.toPx() * progress, center)
    }
}

private fun DrawScope.drawBars(
    series: ChartSeriesUi,
    geometry: Geometry,
    progress: Float,
    colorOf: (index: Int, value: Double) -> Color,
) {
    val width = barWidth(geometry)
    val corner = CornerRadius(min(4.dp.toPx(), width / 2f))
    val base = geometry.y(geometry.baseline)
    series.values.forEachIndexed { index, value ->
        if (value == null || value <= 0.0) return@forEachIndexed
        val grown = staggered(progress, index, series.values.size)
        val top = base - (base - geometry.y(value)) * grown
        val left = geometry.x(index) - width / 2f
        val bar = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(left, top, left + width, base),
                    topLeft = corner,
                    topRight = corner,
                ),
            )
        }
        drawPath(bar, colorOf(index, value))
    }
}

private fun DrawScope.drawRanges(
    series: ChartSeriesUi,
    geometry: Geometry,
    progress: Float,
    brushOf: (index: Int) -> Brush,
) {
    val width = min(barWidth(geometry), 12.dp.toPx())
    series.values.forEachIndexed { index, high ->
        val low = series.lows?.getOrNull(index)
        if (high == null || low == null) return@forEachIndexed
        val top = geometry.y(high)
        val bottom = geometry.y(low)
        val length = max(bottom - top, width) * staggered(progress, index, series.values.size)
        val middle = (top + bottom) / 2f
        drawRoundRect(
            brush = brushOf(index),
            topLeft = Offset(geometry.x(index) - width / 2f, middle - length / 2f),
            size = Size(width, length),
            cornerRadius = CornerRadius(width / 2f),
        )
    }
}

private fun DrawScope.barWidth(geometry: Geometry): Float =
    min(geometry.slotWidth - 2.dp.toPx(), 20.dp.toPx()).coerceAtLeast(2f)

/** Bars follow each other from left to right, all inside the same short reveal. */
private fun staggered(progress: Float, index: Int, count: Int): Float =
    (progress * (1f + STAGGER) - STAGGER * index / count).coerceIn(0f, 1f)

private val AxisGap = 10.dp
private const val MIN_TICK_SPACING = 1.7f
private const val MAX_DOTTED_SLOTS = 14
private const val STAGGER = 0.5f
private val LABEL_STEPS = listOf(1, 2, 3, 4, 5, 6, 7, 8, 10, 12, 15)
