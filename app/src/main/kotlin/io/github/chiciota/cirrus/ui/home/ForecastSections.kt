package io.github.chiciota.cirrus.ui.home

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.WeatherAtmosphereClassifier
import io.github.chiciota.cirrus.domain.model.MetricKind
import io.github.chiciota.cirrus.domain.model.WeatherVisualGroup
import io.github.chiciota.cirrus.ui.components.ChevronRightIcon
import io.github.chiciota.cirrus.ui.components.TemperatureRangeBar
import io.github.chiciota.cirrus.ui.components.WeatherConditionIcon
import io.github.chiciota.cirrus.ui.components.WeatherFormatter
import io.github.chiciota.cirrus.ui.components.WmoWeatherResources
import io.github.chiciota.cirrus.ui.components.fadingSideEdges
import io.github.chiciota.cirrus.ui.components.pressNudge
import io.github.chiciota.cirrus.ui.components.pressScale
import io.github.chiciota.cirrus.ui.components.sharedPanel
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.ui.theme.ThermalScale

/** Space between the screen edge and everything on the home screen. */
internal val ScreenMargin = 20.dp

private val SectionShape = RoundedCornerShape(24.dp)

/** Section heading that also opens the matching chart. */
@Composable
private fun ChartSectionHeader(
    title: String,
    palette: AtmospherePalette,
    onOpenChart: () -> Unit,
) {
    val label = stringResource(R.string.home_temperature_chart_cd, title)
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onOpenChart,
            )
            .heightIn(min = 48.dp)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                onClick {
                    onOpenChart()
                    true
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        SectionTitle(text = title, palette = palette)
        ChevronRightIcon(
            tint = palette.onBackdropSecondary,
            modifier = Modifier.pressNudge(interactionSource),
        )
    }
}

@Composable
internal fun SectionTitle(text: String, palette: AtmospherePalette) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = palette.onBackdropPrimary,
        modifier = Modifier.semantics { heading() },
    )
}

/**
 * The next hours as one line of temperature across the whole width of the screen. Nothing frames
 * it: the hours fade out at the edges, which also shows that there are more of them.
 */
@Composable
internal fun HourlyForecastSection(
    placeId: Long,
    items: List<HourlyForecastItem>,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
    onOpenChart: () -> Unit,
) {
    val showsChance = items.any { it.shownChance() != null }
    val interactionSource = remember { MutableInteractionSource() }
    val levels = remember(items) { temperatureLevels(items.map { it.temperatureC }) }
    // Measured in the size of its own text: at large font sizes Android enlarges small text the most.
    val hourTextSize = MaterialTheme.typography.labelLarge.fontSize
    val hourWidth = maxOf(58.dp, with(LocalDensity.current) { hourTextSize.toDp() } * 3.7f)

    Column {
        ChartSectionHeader(stringResource(R.string.home_section_hourly), palette, onOpenChart)
        val listState = rememberLazyListState()
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = ScreenMargin - 8.dp),
            modifier = Modifier
                .bleed(ScreenMargin)
                .pressScale(interactionSource)
                .sharedPanel(
                    metricPanelKey(placeId, MetricKind.TEMPERATURE, startsWithDays = false),
                    SectionShape,
                )
                .fadingSideEdges(listState)
                .openOnTap(interactionSource, onOpenChart),
        ) {
            itemsIndexed(items = items, key = { _, item -> item.epochSeconds }) { index, item ->
                HourColumn(
                    item = item,
                    before = items.getOrNull(index - 1)?.temperatureC,
                    after = items.getOrNull(index + 1)?.temperatureC,
                    levels = levels,
                    showsChance = showsChance,
                    width = hourWidth,
                    formatter = formatter,
                    palette = palette,
                )
            }
        }
    }
}

/** Lowest temperature and height of the drawing. A mild day must not look like a heatwave. */
private data class TemperatureLevels(val lowest: Double, val span: Double) {
    fun of(celsius: Double): Float = ((celsius - lowest) / span).toFloat()
}

private fun temperatureLevels(temperatures: List<Double?>): TemperatureLevels {
    val known = temperatures.filterNotNull()
    val low = known.minOrNull() ?: 0.0
    val high = known.maxOrNull() ?: 0.0
    val span = maxOf(high - low, MIN_LINE_SPAN_C)
    return TemperatureLevels(lowest = low - (span - (high - low)) / 2.0, span = span)
}

@Composable
private fun HourColumn(
    item: HourlyForecastItem,
    before: Double?,
    after: Double?,
    levels: TemperatureLevels,
    showsChance: Boolean,
    width: Dp,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
) {
    val timeLabel = if (item.isNow) stringResource(R.string.home_now) else formatter.hour(item.hourOfDay)
    val temperature = formatter.temperature(item.temperatureC)
    val chance = item.shownChance()?.let(formatter::chance)
    val spoken = listOfNotNull(
        stringResource(
            R.string.hourly_item_cd,
            timeLabel,
            stringResource(WmoWeatherResources.descriptionRes(item.weatherCode)),
            temperature,
        ),
        chance?.let { stringResource(R.string.precipitation_chance_cd, it) },
    ).joinToString()

    Column(
        modifier = Modifier.width(width).clearAndSetSemantics { contentDescription = spoken },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = timeLabel,
            style = MaterialTheme.typography.labelLarge,
            color = if (item.isNow) palette.onBackdropPrimary else palette.onBackdropSecondary,
            maxLines = 1,
            softWrap = false,
        )
        WeatherConditionIcon(
            weatherCode = item.weatherCode,
            isDay = item.isDay,
            inks = palette.weather,
            size = 32.dp,
            modifier = Modifier.padding(top = 6.dp),
        )
        TemperatureLine(item, before, after, temperature, levels, palette)
        // The line exists for every hour or for none, so columns stay aligned without a gap.
        if (showsChance) {
            Text(
                text = chance.orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                color = palette.onBackdropSecondary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * One hour's piece of the line. Every piece runs between the midpoints to its neighbours and bends
 * towards its own value, so the pieces join into one curve although each is drawn alone.
 */
@Composable
private fun TemperatureLine(
    item: HourlyForecastItem,
    before: Double?,
    after: Double?,
    label: String,
    levels: TemperatureLevels,
    palette: AtmospherePalette,
) {
    val celsius = item.temperatureC
    val start = celsius?.let { ((before ?: it) + it) / 2.0 }
    val end = celsius?.let { ((after ?: it) + it) / 2.0 }
    val crest = if (celsius == null || start == null || end == null) {
        levels.of(levels.lowest + levels.span / 2.0)
    } else {
        levels.of(start * 0.25 + celsius * 0.5 + end * 0.25)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(LineHeight + with(LocalDensity.current) { 22.sp.toDp() })
            .drawWithCache {
                if (celsius == null || start == null || end == null) return@drawWithCache onDrawBehind {}
                val lineTop = size.height - LineHeight.toPx() + LineInset.toPx()
                val travel = LineHeight.toPx() - LineInset.toPx() * 2f
                fun y(value: Double) = lineTop + travel * (1f - levels.of(value))
                val from = if (before == null) size.width / 2f else 0f
                val until = if (after == null) size.width / 2f else size.width
                val path = Path().apply {
                    moveTo(from, y(start))
                    quadraticTo((from + until) / 2f, y(celsius), until, y(end))
                }
                val brush = Brush.horizontalGradient(
                    listOf(start, celsius, end).map { ThermalScale.colorAt(it, palette.weather) },
                )
                val stroke = Stroke(LineWidth.toPx(), cap = StrokeCap.Round)
                val now = Offset(if (before == null) from else size.width / 2f, y(start * 0.25 + celsius * 0.5 + end * 0.25))
                onDrawBehind {
                    drawPath(path, brush, style = stroke)
                    if (item.isNow) {
                        drawCircle(palette.middle, 7.dp.toPx(), now)
                        drawCircle(palette.onBackdropPrimary, 4.5.dp.toPx(), now)
                    }
                }
            },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = palette.onBackdropPrimary,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (LineHeight - LineInset * 2) * (1f - crest)),
        )
    }
}

/** The next days. Bars share one scale and carry the colour of the temperature they stand for. */
@Composable
internal fun DailyForecastSection(
    placeId: Long,
    items: List<DailyForecastItem>,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
    onOpenChart: () -> Unit,
) {
    val showsChance = items.any { it.shownChance() != null }
    val interactionSource = remember { MutableInteractionSource() }
    val fontScale = LocalDensity.current.fontScale

    Column {
        ChartSectionHeader(stringResource(R.string.home_section_daily), palette, onOpenChart)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .pressScale(interactionSource)
                .sharedPanel(
                    metricPanelKey(placeId, MetricKind.TEMPERATURE, startsWithDays = true),
                    SectionShape,
                )
                .openOnTap(interactionSource, onOpenChart),
        ) {
            val isStacked = fontScale >= 1.45f || maxWidth < 310.dp
            Column {
                items.forEach { item ->
                    DayRow(item, showsChance, isStacked, formatter, palette)
                }
            }
        }
    }
}

@Composable
private fun DayRow(
    item: DailyForecastItem,
    showsChance: Boolean,
    isStacked: Boolean,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
) {
    val day = if (item.isToday) stringResource(R.string.home_today) else formatter.shortDay(item.dateIso)
    val low = formatter.temperature(item.minTempC)
    val high = formatter.temperature(item.maxTempC)
    val chance = item.shownChance()?.let(formatter::chance)
    val spoken = listOfNotNull(
        stringResource(
            R.string.daily_item_cd,
            day,
            stringResource(WmoWeatherResources.descriptionRes(item.weatherCode)),
            low,
            high,
        ),
        chance?.let { stringResource(R.string.precipitation_chance_cd, it) },
    ).joinToString()
    val row = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }

    val icon: @Composable () -> Unit = {
        WeatherConditionIcon(item.weatherCode, isDay = true, inks = palette.weather, size = 28.dp)
    }
    val bar: @Composable (Modifier) -> Unit = { modifier ->
        TemperatureRangeBar(
            dayMin = item.minTempC,
            dayMax = item.maxTempC,
            weekMin = item.weekMinC,
            weekMax = item.weekMaxC,
            now = item.currentTempC,
            palette = palette,
            modifier = modifier.height(12.dp),
        )
    }

    if (isStacked) {
        Column(row.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DayText(day, palette.onBackdropPrimary, Modifier.weight(1f))
                if (chance != null) DayText(chance, palette.onBackdropSecondary)
                icon()
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DayText(low, palette.onBackdropSecondary)
                bar(Modifier.weight(1f))
                DayText(high, palette.onBackdropPrimary)
            }
        }
    } else {
        Row(
            modifier = row.heightIn(min = 46.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = day,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (item.isToday) FontWeight.Medium else FontWeight.Normal,
                color = palette.onBackdropPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(60.dp),
            )
            icon()
            if (showsChance) {
                Text(
                    text = chance.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.onBackdropSecondary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.width(38.dp),
                )
            }
            DayText(low, palette.onBackdropSecondary, Modifier.width(38.dp), TextAlign.End)
            bar(Modifier.weight(1f).padding(horizontal = 4.dp))
            DayText(high, palette.onBackdropPrimary, Modifier.width(38.dp), TextAlign.Start)
        }
    }
}

@Composable
private fun DayText(
    text: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = color,
        textAlign = align,
        maxLines = 1,
        softWrap = false,
        modifier = modifier,
    )
}

private fun HourlyForecastItem.shownChance(): Int? =
    shownChance(precipitationProbabilityPercent, weatherCode)

private fun DailyForecastItem.shownChance(): Int? =
    shownChance(precipitationProbabilityMaxPercent, weatherCode)

/**
 * A small chance of rain is noise and only clutters the list. Next to an icon with rain it is the
 * answer to the obvious question, so there it is shown no matter how small.
 */
internal fun shownChance(percent: Int?, weatherCode: Int?): Int? = percent?.takeIf {
    it >= MIN_SHOWN_CHANCE_PERCENT || (it > 0 && drawsPrecipitation(weatherCode))
}

private fun drawsPrecipitation(weatherCode: Int?): Boolean =
    when (WeatherAtmosphereClassifier.classifyWeatherCode(weatherCode)) {
        WeatherVisualGroup.PRECIPITATION, WeatherVisualGroup.STORM -> true
        else -> false
    }

/** Lets a list reach the edges of the screen from inside a padded parent. */
private fun Modifier.bleed(margin: Dp): Modifier = layout { measurable, constraints ->
    val extra = (margin * 2).roundToPx()
    val width = constraints.maxWidth + extra
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

/**
 * Makes a whole surface react to a tap without adding a second, unlabelled button for TalkBack: the
 * section header above it is the accessible way to the same chart.
 */
private fun Modifier.openOnTap(
    interactionSource: MutableInteractionSource,
    onTap: () -> Unit,
): Modifier = pointerInput(onTap) {
    detectTapGestures(
        onPress = { position ->
            val press = PressInteraction.Press(position)
            interactionSource.emit(press)
            val released = tryAwaitRelease()
            interactionSource.emit(
                if (released) PressInteraction.Release(press) else PressInteraction.Cancel(press),
            )
        },
        onTap = { onTap() },
    )
}

private const val MIN_SHOWN_CHANCE_PERCENT = 20
private const val MIN_LINE_SPAN_C = 6.0
private val LineHeight = 58.dp
private val LineInset = 9.dp
private val LineWidth = 2.5.dp
