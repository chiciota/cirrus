package io.github.chiciota.cirrus.ui.details

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.model.AppSettings
import io.github.chiciota.cirrus.domain.model.ChartForm
import io.github.chiciota.cirrus.domain.model.ChartSeries
import io.github.chiciota.cirrus.domain.model.LunarPhase
import io.github.chiciota.cirrus.domain.model.MetricKind
import io.github.chiciota.cirrus.domain.model.MetricTimeline
import io.github.chiciota.cirrus.domain.model.SeriesId
import io.github.chiciota.cirrus.domain.model.SunDay
import io.github.chiciota.cirrus.domain.model.TimelineSlot
import io.github.chiciota.cirrus.ui.components.BackArrowIcon
import io.github.chiciota.cirrus.ui.components.CirrusMotion
import io.github.chiciota.cirrus.ui.components.MoonDisc
import io.github.chiciota.cirrus.ui.components.RangeToggle
import io.github.chiciota.cirrus.ui.components.WeatherFormatter
import io.github.chiciota.cirrus.ui.components.WindDial
import io.github.chiciota.cirrus.ui.components.rememberRevealOnce
import io.github.chiciota.cirrus.ui.components.rememberWeatherFormatter
import io.github.chiciota.cirrus.ui.components.sharedPanel
import io.github.chiciota.cirrus.ui.home.HomeUiState
import io.github.chiciota.cirrus.ui.home.MetricHeader
import io.github.chiciota.cirrus.ui.home.WeatherMetricItem
import io.github.chiciota.cirrus.ui.home.metricPanelKey
import io.github.chiciota.cirrus.ui.home.valueWithQuietUnit
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalAtmospherePalette
import kotlin.math.roundToInt

private val PanelShape = RoundedCornerShape(28.dp)
private val MainChartHeight = 196.dp
private val SecondaryChartHeight = 116.dp

@Composable
fun MetricDetailScreen(
    placeId: Long,
    kind: MetricKind,
    startsWithDays: Boolean,
    content: HomeUiState.Content?,
    state: MetricDetailUiState,
    settings: AppSettings,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAtmospherePalette.current
    val formatter = rememberWeatherFormatter(settings)
    var showsDays by rememberSaveable { mutableStateOf(startsWithDays) }
    val detail = state.detail
    val timeline = if (showsDays) detail?.daily ?: detail?.hourly else detail?.hourly ?: detail?.daily

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        DetailTopBar(cityName = content?.place?.name.orEmpty(), palette = palette, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Surface(
                shape = PanelShape,
                color = palette.cardSurface,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .sharedPanel(metricPanelKey(placeId, kind), PanelShape),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    MetricHeader(
                        kind = kind,
                        title = formatter.metricTitle(kind),
                        palette = palette,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    when {
                        detail == null && state.isLoading ->
                            Spacer(modifier = Modifier.height(MainChartHeight + 160.dp))

                        timeline == null -> EmptyChart(palette)
                        else -> ChartArea(
                            kind = kind,
                            hourly = detail?.hourly,
                            daily = detail?.daily,
                            showsDays = timeline === detail?.daily,
                            onShowDays = { showsDays = it },
                            isSouthernHemisphere = (content?.place?.latitude ?: 0.0) < 0.0,
                            formatter = formatter,
                            palette = palette,
                        )
                    }
                }
            }

            if (timeline != null && content != null) {
                val facts = detailFacts(kind, timeline, content, formatter)
                if (facts.isNotEmpty()) FactsCard(facts, palette)
            }

            // Waits for the data, otherwise it would jump down once the facts appear above it.
            if (!state.isLoading) {
                Text(
                    text = stringResource(aboutText(kind)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onBackdropSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun DetailTopBar(
    cityName: String,
    palette: AtmospherePalette,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            val backLabel = stringResource(R.string.nav_back_cd)
            BackArrowIcon(
                tint = palette.onBackdropPrimary,
                modifier = Modifier.semantics { contentDescription = backLabel },
            )
        }
        Text(
            text = cityName,
            style = MaterialTheme.typography.titleLarge,
            color = palette.onBackdropPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EmptyChart(palette: AtmospherePalette) {
    Text(
        text = stringResource(R.string.chart_empty),
        style = MaterialTheme.typography.bodyLarge,
        color = palette.onCardPrimary,
        modifier = Modifier.padding(vertical = 24.dp),
    )
}

@Composable
private fun ChartArea(
    kind: MetricKind,
    hourly: MetricTimeline?,
    daily: MetricTimeline?,
    showsDays: Boolean,
    onShowDays: (Boolean) -> Unit,
    isSouthernHemisphere: Boolean,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
) {
    if (hourly != null && daily != null) {
        RangeToggle(
            options = listOf(
                stringResource(R.string.chart_range_24h),
                stringResource(R.string.chart_range_days),
            ),
            selectedIndex = if (showsDays) 1 else 0,
            onSelect = { onShowDays(it == 1) },
            palette = palette,
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
    AnimatedContent(
        targetState = showsDays,
        transitionSpec = CirrusMotion.contentSwap(),
        label = "chartRange",
    ) { days ->
        val timeline = (if (days) daily else hourly) ?: return@AnimatedContent
        TimelineSection(
            kind = kind,
            timeline = timeline,
            isSouthernHemisphere = isSouthernHemisphere,
            formatter = formatter,
            palette = palette,
        )
    }
}

@Composable
private fun TimelineSection(
    kind: MetricKind,
    timeline: MetricTimeline,
    isSouthernHemisphere: Boolean,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val index = selected.coerceIn(0, timeline.slots.lastIndex)
    val haptics = LocalHapticFeedback.current
    val reveal = rememberRevealOnce()
    val referenceDate = timeline.slots.first().dateIso
    val slotLabels = remember(timeline, formatter) {
        timeline.slots.map { slot ->
            when (slot) {
                is TimelineSlot.Hour -> formatter.hour(slot.hourOfDay)
                is TimelineSlot.Day -> if (timeline.slots.size > MAX_WEEKDAY_LABELS) {
                    formatter.shortDate(slot.dateIso)
                } else {
                    formatter.shortDay(slot.dateIso)
                }
            }
        }
    }
    val onSelect: (Int) -> Unit = { target ->
        if (target != selected) {
            selected = target
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }

    // Pollen has no headline series: every species gets its own small chart instead.
    val isPollen = kind == MetricKind.POLLEN
    val (panels, quietSeries) = remember(timeline) {
        if (isPollen) {
            val (active, quiet) = timeline.panels.partition { panel ->
                panel.series.any { series -> series.values.any { it != null && it > 0.0 } }
            }
            active to quiet.flatMap { it.series }
        } else {
            timeline.panels to emptyList()
        }
    }

    val charts = remember(panels, formatter) {
        panels.map { ChartPanelMapper.map(it, formatter::toDisplay) }
    }
    val axisLabels = rememberAxisLabels(charts, formatter, palette)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (panels.isNotEmpty()) {
            Readout(
                kind = kind,
                timeline = timeline,
                index = index,
                timeLabel = slotTitle(timeline.slots[index], index, referenceDate, formatter),
                showsHeadline = !isPollen,
                isSouthernHemisphere = isSouthernHemisphere,
                formatter = formatter,
                palette = palette,
            )
        }
        panels.forEachIndexed { panelIndex, panel ->
            val isMain = panelIndex == 0 && !isPollen
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!isMain) {
                    PanelTitle(panel.series.first(), index, formatter, palette)
                }
                TimelineChart(
                    panel = charts[panelIndex],
                    slotLabels = slotLabels,
                    tickLabels = axisLabels[panelIndex],
                    palette = palette,
                    selectedIndex = index,
                    onSelect = onSelect,
                    reveal = reveal,
                    description = stringResource(
                        R.string.chart_cd,
                        panel.series.joinToString { formatter.seriesName(it.id) },
                    ),
                    selectedDescription = spokenValues(
                        slot = formatter.spokenSlot(timeline.slots[index], referenceDate),
                        series = panel.series,
                        index = index,
                        formatter = formatter,
                    ),
                    height = if (isMain) MainChartHeight else SecondaryChartHeight,
                )
            }
        }
        if (quietSeries.isNotEmpty()) {
            Text(
                text = if (panels.isEmpty()) {
                    stringResource(R.string.chart_pollen_all_clear)
                } else {
                    stringResource(
                        R.string.chart_pollen_none,
                        quietSeries.joinToString { formatter.seriesName(it.id) },
                    )
                },
                style = MaterialTheme.typography.bodyLarge,
                color = palette.onCardPrimary,
            )
        }
    }
}

/** The exact values of the selected hour or day. Its height does not depend on the selection. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Readout(
    kind: MetricKind,
    timeline: MetricTimeline,
    index: Int,
    timeLabel: String,
    showsHeadline: Boolean,
    isSouthernHemisphere: Boolean,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
) {
    val mainPanel = timeline.panels.first()
    val headline = mainPanel.series.first()
    val headlineName = formatter.seriesName(headline.id)
    // The panel title already names most metrics; anything else needs to say what the number is.
    val namesHeadline = showsHeadline && mainPanel.series.size == 1 &&
        headlineName != formatter.metricTitle(kind)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = if (namesHeadline) "$timeLabel · $headlineName" else timeLabel,
                style = MaterialTheme.typography.labelLarge,
                color = palette.onCardSecondary,
            )
            if (showsHeadline) {
                Text(
                    text = valueWithQuietUnit(
                        formatter.exactOrMissing(
                            id = headline.id,
                            value = headline.values[index],
                            low = headline.lows?.get(index),
                        ),
                        MaterialTheme.typography.titleMedium,
                    ),
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.onCardPrimary,
                )
                val note = readoutNote(kind, timeline, index, formatter)
                if (note != null) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onCardSecondary,
                    )
                }
                if (mainPanel.series.size > 1) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        mainPanel.series.forEachIndexed { seriesIndex, series ->
                            val name = formatter.seriesName(series.id)
                            LegendEntry(
                                text = if (seriesIndex == 0) {
                                    name
                                } else {
                                    "$name ${formatter.exactOrMissing(series.id, series.values[index])}"
                                },
                                color = if (seriesIndex == 0) {
                                    palette.chartPrimary
                                } else {
                                    palette.chartSecondary
                                },
                                palette = palette,
                            )
                        }
                    }
                }
            }
        }
        ReadoutPicture(timeline, index, isSouthernHemisphere, palette)
    }
}

/** A wind arrow or moon disc that follows the selected slot. */
@Composable
private fun ReadoutPicture(
    timeline: MetricTimeline,
    index: Int,
    isSouthernHemisphere: Boolean,
    palette: AtmospherePalette,
) {
    val track = palette.onCardSecondary.copy(alpha = 0.24f)
    val degrees = timeline.windDirectionsDegrees?.getOrNull(index)
    val phaseAngle = timeline.moonPhaseAnglesDegrees?.getOrNull(index)
    if (degrees != null) {
        val heading = animateFloatAsState(
            targetValue = unwrappedHeading(degrees),
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "windHeading",
        )
        WindDial(
            fromDegrees = { heading.value },
            color = palette.accent,
            trackColor = track,
            reveal = { 1f },
            size = 64.dp,
        )
    } else if (phaseAngle != null) {
        MoonDisc(
            phaseAngleDegrees = phaseAngle,
            isSouthernHemisphere = isSouthernHemisphere,
            litColor = palette.moonLit,
            shadowColor = palette.moonShadow,
            size = 64.dp,
        )
    }
}

/** Keeps turning the short way round, so 350° to 10° moves by 20° and not by 340°. */
@Composable
private fun unwrappedHeading(degrees: Int): Float {
    var heading by remember { mutableFloatStateOf(degrees.toFloat()) }
    val turn = (degrees - heading).mod(360f)
    val next = heading + if (turn > 180f) turn - 360f else turn
    if (next != heading) heading = next
    return heading
}

@Composable
private fun LegendEntry(text: String, color: Color, palette: AtmospherePalette) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(modifier = Modifier.size(width = 14.dp, height = 3.dp)) {
            drawRoundRect(color, cornerRadius = CornerRadius(size.height / 2f))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = palette.onCardSecondary,
        )
    }
}

@Composable
private fun PanelTitle(
    series: ChartSeries,
    index: Int,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HorizontalDivider(color = palette.cardBorder)
        LabelValueRow(
            label = formatter.seriesName(series.id),
            value = formatter.exactOrMissing(series.id, series.values[index], series.lows?.get(index)),
            palette = palette,
        )
    }
}

@Composable
private fun LabelValueRow(
    label: String,
    value: String,
    palette: AtmospherePalette,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.onCardSecondary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.onCardPrimary,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun FactsCard(facts: List<Pair<String, String>>, palette: AtmospherePalette) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
            facts.forEachIndexed { index, (label, value) ->
                if (index > 0) HorizontalDivider(color = palette.cardBorder)
                LabelValueRow(label, value, palette, Modifier.padding(vertical = 13.dp))
            }
        }
    }
}

@Composable
private fun slotTitle(
    slot: TimelineSlot,
    index: Int,
    referenceDate: String,
    formatter: WeatherFormatter,
): String = if (slot is TimelineSlot.Day && index == 0) {
    stringResource(R.string.home_today)
} else {
    formatter.slot(slot, referenceDate)
}

private fun readoutNote(
    kind: MetricKind,
    timeline: MetricTimeline,
    index: Int,
    formatter: WeatherFormatter,
): String? {
    val value = timeline.panels.first().series.first().values[index]
    return when (kind) {
        MetricKind.UV -> value?.let(formatter::uvLevel)
        MetricKind.AIR_QUALITY -> value?.let { formatter.aqiLevel(it.roundToInt()) }
        MetricKind.WIND -> timeline.windDirectionsDegrees?.getOrNull(index)?.let(formatter::windFrom)
        MetricKind.MOON -> timeline.moonPhaseAnglesDegrees?.getOrNull(index)
            ?.let { formatter.lunarPhase(LunarPhase.fromAngle(it)) }

        else -> null
    }
}

private fun spokenValues(
    slot: String,
    series: List<ChartSeries>,
    index: Int,
    formatter: WeatherFormatter,
): String = buildString {
    append(slot)
    series.forEach {
        append(", ")
        if (series.size > 1) append(formatter.seriesName(it.id)).append(' ')
        append(formatter.exactOrMissing(it.id, it.values[index], it.lows?.get(index)))
    }
}

@Composable
private fun detailFacts(
    kind: MetricKind,
    timeline: MetricTimeline,
    content: HomeUiState.Content,
    formatter: WeatherFormatter,
): List<Pair<String, String>> {
    val metric = content.metrics.firstOrNull { it.kind == kind }
    return when {
        kind == MetricKind.POLLEN -> emptyList()
        metric is WeatherMetricItem.Sun -> sunFacts(metric, formatter)
        metric is WeatherMetricItem.Moon -> moonFacts(metric, timeline, content, formatter)
        else -> extremes(timeline, formatter)
    }
}

@Composable
private fun sunFacts(
    sun: WeatherMetricItem.Sun,
    formatter: WeatherFormatter,
): List<Pair<String, String>> = buildList {
    sun.sunriseTime?.let { add(stringResource(R.string.sun_sunrise) to it) }
    sun.sunsetTime?.let { add(stringResource(R.string.sun_sunset) to it) }
    (sun.day as? SunDay.Regular)?.let {
        add(stringResource(R.string.fact_daylight) to formatter.duration(it.daylightMinutes))
    }
}

@Composable
private fun moonFacts(
    moon: WeatherMetricItem.Moon,
    timeline: MetricTimeline,
    content: HomeUiState.Content,
    formatter: WeatherFormatter,
): List<Pair<String, String>> = buildList {
    val today = timeline.slots.first().dateIso
    moon.info.nextRiseEpochSeconds?.let {
        add(stringResource(R.string.fact_moonrise) to formatter.timeOfDay(it, content.zone, today))
    }
    moon.info.nextSetEpochSeconds?.let {
        add(stringResource(R.string.fact_moonset) to formatter.timeOfDay(it, content.zone, today))
    }
    val phases = listOf(
        R.string.fact_next_full_moon to moon.info.nextFullMoonEpochSeconds,
        R.string.fact_next_new_moon to moon.info.nextNewMoonEpochSeconds,
    )
    phases.sortedBy { it.second }.forEach { (label, epoch) ->
        add(stringResource(label) to formatter.dayAndMonth(epoch, content.zone))
    }
}

@Composable
private fun extremes(
    timeline: MetricTimeline,
    formatter: WeatherFormatter,
): List<Pair<String, String>> {
    val panel = timeline.panels.first()
    val series = panel.series.first()
    val reference = timeline.slots.first().dateIso
    fun describe(index: Int, value: Double) =
        "${formatter.exact(series.id, value)} · ${formatter.slot(timeline.slots[index], reference)}"

    val highs = series.values.withIndex().mapNotNull { (index, value) -> value?.let { index to it } }
    val lows = (series.lows ?: series.values).withIndex()
        .mapNotNull { (index, value) -> value?.let { index to it } }
    val highest = highs.maxByOrNull { it.second } ?: return emptyList()
    val lowest = lows.minByOrNull { it.second } ?: return emptyList()

    return buildList {
        // A sum over gaps would look like less rain than there is, so it needs complete data.
        if (series.id == SeriesId.PRECIPITATION_AMOUNT && series.values.all { it != null }) {
            add(stringResource(R.string.fact_total) to formatter.exact(series.id, highs.sumOf { it.second }))
        }
        if (highest.second != lowest.second) {
            add(stringResource(R.string.fact_highest) to describe(highest.first, highest.second))
            if (panel.form != ChartForm.BARS) {
                add(stringResource(R.string.fact_lowest) to describe(lowest.first, lowest.second))
            }
        }
        val gusts = panel.series.firstOrNull { it.id == SeriesId.WIND_GUSTS }?.values.orEmpty()
        gusts.withIndex().filter { it.value != null }.maxByOrNull { it.value ?: 0.0 }?.let { (index, gust) ->
            add(stringResource(R.string.fact_strongest_gust) to describe(index, requireNotNull(gust)))
        }
    }
}

private fun aboutText(kind: MetricKind): Int = when (kind) {
    MetricKind.TEMPERATURE -> R.string.about_temperature
    MetricKind.PRECIPITATION -> R.string.about_precipitation
    MetricKind.WIND -> R.string.about_wind
    MetricKind.UV -> R.string.about_uv
    MetricKind.AIR_QUALITY -> R.string.about_air_quality
    MetricKind.HUMIDITY -> R.string.about_humidity
    MetricKind.PRESSURE -> R.string.about_pressure
    MetricKind.VISIBILITY -> R.string.about_visibility
    MetricKind.POLLEN -> R.string.about_pollen
    MetricKind.SUN -> R.string.about_sun
    MetricKind.MOON -> R.string.about_moon
}

private const val MAX_WEEKDAY_LABELS = 14
