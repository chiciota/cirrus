package io.github.chiciota.cirrus.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.ChartMath
import io.github.chiciota.cirrus.domain.model.MetricKind
import io.github.chiciota.cirrus.domain.model.SeriesId
import io.github.chiciota.cirrus.domain.model.SunDay
import io.github.chiciota.cirrus.ui.components.LevelMeter
import io.github.chiciota.cirrus.ui.components.LevelScale
import io.github.chiciota.cirrus.ui.components.MoonDisc
import io.github.chiciota.cirrus.ui.components.RainBars
import io.github.chiciota.cirrus.ui.components.SparkLine
import io.github.chiciota.cirrus.ui.components.SunPath
import io.github.chiciota.cirrus.ui.components.WeatherFormatter
import io.github.chiciota.cirrus.ui.components.WindDial
import io.github.chiciota.cirrus.ui.components.airQualityBands
import io.github.chiciota.cirrus.ui.components.pressScale
import io.github.chiciota.cirrus.ui.components.rememberRevealOnce
import io.github.chiciota.cirrus.ui.components.sharedPanel
import io.github.chiciota.cirrus.ui.components.uvBands
import io.github.chiciota.cirrus.ui.components.withoutUnit
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import kotlin.math.roundToInt

val MetricCardShape = RoundedCornerShape(22.dp)

/** Key shared by a card and its detail panel, so one can morph into the other. */
fun metricPanelKey(placeId: Long, kind: MetricKind, startsWithDays: Boolean = false): String =
    "metric-$placeId-$kind-$startsWithDays"

/** Two cards next to each other, or one below the other when the text needs the whole width. */
@Composable
fun metricColumnCount(): Int {
    val density = LocalDensity.current
    val width = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }
    return if (density.fontScale >= 1.8f || width < 300.dp) 1 else 2
}

@Composable
fun MetricCardRow(
    placeId: Long,
    metrics: List<WeatherMetricItem>,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
    isWide: Boolean,
    onOpenMetric: (MetricKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isOnScreen by remember { mutableStateOf(false) }
    val reveal = rememberRevealOnce(isOnScreen = isOnScreen)

    Row(
        modifier = modifier
            .onPlaced { isOnScreen = true }
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        metrics.forEach { metric ->
            MetricCard(
                placeId = placeId,
                metric = metric,
                formatter = formatter,
                palette = palette,
                isWide = isWide,
                reveal = reveal,
                onClick = { onOpenMetric(metric.kind) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun MetricCard(
    placeId: Long,
    metric: WeatherMetricItem,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
    isWide: Boolean,
    reveal: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val title = formatter.metricTitle(metric.kind)
    val texts = metricTexts(metric, formatter)
    val spoken = (listOf(title, texts.value) + texts.notes).joinToString()

    Surface(
        shape = MetricCardShape,
        color = palette.cardSurface,
        modifier = modifier
            .pressScale(interactionSource)
            .sharedPanel(metricPanelKey(placeId, metric.kind), MetricCardShape)
            .clip(MetricCardShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.onCardPrimary),
                onClickLabel = stringResource(R.string.action_open_chart),
                role = Role.Button,
                onClick = onClick,
            )
            // One label per card. Android asks for all of them again after every scroll step.
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        if (metric.isQuiet) {
            QuietContent(title, texts, palette)
        } else {
            Column(modifier = Modifier.heightIn(min = 140.dp).padding(18.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.onCardSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                MetricContent(metric, texts, isWide, formatter, palette, reveal)
            }
        }
    }
}

/** A zero that stays a zero needs one line, not a card with an empty picture. */
@Composable
private fun QuietContent(title: String, texts: MetricTexts, palette: AtmospherePalette) {
    Row(
        modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = palette.onCardSecondary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = texts.value,
            style = MaterialTheme.typography.titleMedium,
            color = palette.onCardPrimary,
        )
    }
}

@Composable
private fun ColumnScope.MetricContent(
    metric: WeatherMetricItem,
    texts: MetricTexts,
    isWide: Boolean,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
    reveal: () -> Float,
) {
    when {
        metric is WeatherMetricItem.Precipitation && metric.isExpected ->
            RainContent(metric, texts, formatter, palette, reveal)

        metric is WeatherMetricItem.Sun && metric.day is SunDay.Regular ->
            SunContent(metric, texts, isWide, palette, reveal)

        metric is WeatherMetricItem.Wind || metric is WeatherMetricItem.Moon -> Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricValue(texts, palette, Modifier.weight(1f), isName = metric is WeatherMetricItem.Moon)
            Box(modifier = Modifier.align(Alignment.Bottom)) {
                MetricVisual(metric, palette, reveal)
            }
        }

        else -> {
            MetricValue(texts, palette)
            Spacer(modifier = Modifier.weight(1f).heightIn(min = 12.dp))
            MetricVisual(metric, palette, reveal)
            rangeNote(metric, formatter)?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.onCardSecondary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

/** The one card that gets the whole width: when it will rain matters more than any other detail. */
@Composable
private fun RainContent(
    metric: WeatherMetricItem.Precipitation,
    texts: MetricTexts,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
    reveal: () -> Float,
) {
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = valueWithQuietUnit(texts.value, MaterialTheme.typography.bodyMedium),
            style = MaterialTheme.typography.headlineMedium,
            color = palette.onCardPrimary,
        )
        Text(
            text = texts.notes.joinToString("\n"),
            style = MaterialTheme.typography.bodySmall,
            color = palette.onCardSecondary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(modifier = Modifier.height(14.dp))
    RainBars(
        values = metric.hourlyMm,
        scaleMax = maxOf(metric.hourlyMm.filterNotNull().maxOrNull() ?: 0.0, MIN_RAIN_SCALE_MM),
        color = palette.weather.rain,
        trackColor = palette.onCardSecondary.copy(alpha = TRACK_ALPHA),
        reveal = reveal,
        modifier = Modifier.fillMaxWidth().height(56.dp),
    )
    Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        repeat(AXIS_LABELS) { index ->
            val hour = (metric.firstHourOfDay + index * metric.hourlyMm.size / AXIS_LABELS) % HOURS_PER_DAY
            Text(
                text = if (index == 0) stringResource(R.string.home_now) else formatter.hour(hour),
                style = MaterialTheme.typography.labelMedium,
                color = palette.onCardSecondary,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ColumnScope.SunContent(
    metric: WeatherMetricItem.Sun,
    texts: MetricTexts,
    isWide: Boolean,
    palette: AtmospherePalette,
    reveal: () -> Float,
) {
    SunPath(
        altitudesDegrees = metric.altitudesDegrees,
        dayProgress = metric.dayProgress,
        inks = palette.weather,
        lightColor = palette.chartSecondary,
        trackColor = palette.onCardSecondary.copy(alpha = STRONG_TRACK_ALPHA),
        surface = palette.cardSurface.compositeOver(palette.middle),
        reveal = reveal,
        modifier = Modifier.fillMaxWidth().height(if (isWide) 84.dp else 60.dp),
    )
    Spacer(modifier = Modifier.weight(1f).heightIn(min = 6.dp))
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        SunTime(stringResource(R.string.sun_sunrise), metric.sunriseTime.orEmpty(), Alignment.Start, palette)
        if (isWide) {
            Text(
                text = texts.notes.last(),
                style = MaterialTheme.typography.bodySmall,
                color = palette.onCardSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
        }
        SunTime(stringResource(R.string.sun_sunset), metric.sunsetTime.orEmpty(), Alignment.End, palette)
    }
}

@Composable
private fun SunTime(label: String, time: String, align: Alignment.Horizontal, palette: AtmospherePalette) {
    Column(horizontalAlignment = align) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = palette.onCardSecondary)
        Text(text = time, style = MaterialTheme.typography.titleMedium, color = palette.onCardPrimary)
    }
}

/** @param isName the value is a phrase and not a number, so it needs a smaller size to fit. */
@Composable
private fun MetricValue(
    texts: MetricTexts,
    palette: AtmospherePalette,
    modifier: Modifier = Modifier,
    isName: Boolean = false,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = if (isName) {
                AnnotatedString(texts.value)
            } else {
                valueWithQuietUnit(texts.value, MaterialTheme.typography.bodyMedium)
            },
            style = if (isName) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineMedium,
            color = palette.onCardPrimary,
        )
        if (texts.notes.isNotEmpty()) {
            Text(
                text = texts.notes.joinToString("\n"),
                style = MaterialTheme.typography.bodySmall,
                color = palette.onCardSecondary,
            )
        }
    }
}

/** Headline and supporting lines of a card. TalkBack reads the same. */
private data class MetricTexts(val value: String, val notes: List<String>) {
    constructor(value: String, vararg notes: String?) : this(value, notes.filterNotNull())
}

@Composable
private fun metricTexts(metric: WeatherMetricItem, formatter: WeatherFormatter): MetricTexts = when (metric) {
    is WeatherMetricItem.Precipitation -> MetricTexts(
        if (metric.isExpected) formatter.millimeters(metric.totalMm) else stringResource(R.string.metric_none),
        stringResource(R.string.metric_next_24h),
        metric.maxProbabilityPercent?.takeIf { it > 0 }
            ?.let { stringResource(R.string.metric_precipitation_chance, formatter.chance(it)) },
    )

    is WeatherMetricItem.Wind -> MetricTexts(
        formatter.wind(metric.speedKmh),
        metric.directionDegrees?.let(formatter::windFrom),
        metric.gustsKmh?.let { stringResource(R.string.metric_wind_gusts, formatter.wind(it).withoutUnit()) },
    )

    is WeatherMetricItem.Uv -> MetricTexts(
        metric.index.roundToInt().toString(),
        formatter.uvLevel(metric.index),
        metric.peakNext24Hours?.roundToInt()?.takeIf { it > metric.index.roundToInt() }
            ?.let { stringResource(R.string.metric_uv_peak, it) },
    )

    is WeatherMetricItem.AirQuality -> MetricTexts(
        metric.europeanAqi.toString(),
        formatter.aqiLevel(metric.europeanAqi),
    )

    is WeatherMetricItem.Humidity -> MetricTexts(
        formatter.percent(metric.percent),
        metric.dewPointC?.let { stringResource(R.string.metric_dew_point, formatter.temperature(it)) },
    )

    is WeatherMetricItem.Pressure -> MetricTexts(
        formatter.pressure(metric.hpa),
        metric.tendency?.let(formatter::tendency),
    )

    is WeatherMetricItem.Visibility -> MetricTexts(formatter.visibility(metric.meters))

    is WeatherMetricItem.Pollen -> MetricTexts(
        metric.grainsPerCubicMeter.roundToInt().toString(),
        stringResource(R.string.metric_pollen_dominant, formatter.seriesName(metric.dominant)),
    )

    is WeatherMetricItem.Sun -> when (val day = metric.day) {
        SunDay.PolarDay -> MetricTexts(
            stringResource(R.string.sun_polar_day),
            stringResource(R.string.sun_polar_day_note),
        )

        SunDay.PolarNight -> MetricTexts(
            stringResource(R.string.sun_polar_night),
            stringResource(R.string.sun_polar_night_note),
        )

        is SunDay.Regular -> MetricTexts(
            "${stringResource(R.string.sun_sunrise)} ${metric.sunriseTime.orEmpty()}",
            "${stringResource(R.string.sun_sunset)} ${metric.sunsetTime.orEmpty()}",
            stringResource(R.string.sun_daylight, formatter.duration(day.daylightMinutes)),
        )
    }

    is WeatherMetricItem.Moon -> MetricTexts(
        formatter.lunarPhase(metric.info.phase),
        stringResource(
            R.string.metric_moon_illuminated,
            (metric.info.illuminatedFraction * 100).roundToInt(),
        ),
    )
}

/** Says what a line without axes shows: its time and its lowest and highest value. */
@Composable
private fun rangeNote(metric: WeatherMetricItem, formatter: WeatherFormatter): String? {
    val range = when (metric) {
        is WeatherMetricItem.Pressure -> formatter.range(SeriesId.PRESSURE, metric.next24HoursHpa)
        is WeatherMetricItem.Visibility -> formatter.range(SeriesId.VISIBILITY, metric.next24HoursMeters)
        else -> null
    }
    return range?.let { stringResource(R.string.metric_range_24h, it) }
}

@Composable
private fun MetricVisual(
    metric: WeatherMetricItem,
    palette: AtmospherePalette,
    reveal: () -> Float,
) {
    val track = palette.onCardSecondary.copy(alpha = TRACK_ALPHA)
    val surface = palette.cardSurface.compositeOver(palette.middle)
    when (metric) {
        is WeatherMetricItem.Wind -> metric.directionDegrees?.let { degrees ->
            WindDial(
                fromDegrees = { degrees.toFloat() },
                color = palette.accent,
                trackColor = palette.onCardSecondary.copy(alpha = STRONG_TRACK_ALPHA),
                reveal = reveal,
            )
        }

        is WeatherMetricItem.Uv -> LevelScale(
            bands = remember(palette) { uvBands(palette.weather) },
            value = metric.index,
            markerColor = palette.onCardPrimary,
            surface = surface,
            reveal = reveal,
        )

        is WeatherMetricItem.AirQuality -> LevelScale(
            bands = remember(palette) { airQualityBands(palette.weather) },
            value = metric.europeanAqi.toDouble(),
            markerColor = palette.onCardPrimary,
            surface = surface,
            reveal = reveal,
        )

        is WeatherMetricItem.Humidity -> LevelMeter(
            fraction = metric.percent / 100f,
            color = palette.weather.rain,
            trackColor = track,
            reveal = reveal,
        )

        is WeatherMetricItem.Pressure -> TrendLine(
            values = metric.next24HoursHpa,
            minSpan = MIN_PRESSURE_SPAN_HPA,
            zeroBased = false,
            palette = palette,
            surface = surface,
            reveal = reveal,
        )

        is WeatherMetricItem.Visibility -> TrendLine(
            values = metric.next24HoursMeters,
            minSpan = MIN_VISIBILITY_SPAN_M,
            zeroBased = true,
            palette = palette,
            surface = surface,
            reveal = reveal,
        )

        is WeatherMetricItem.Moon -> MoonDisc(
            phaseAngleDegrees = metric.info.phaseAngleDegrees,
            isSouthernHemisphere = metric.isSouthernHemisphere,
            inks = palette.weather,
        )

        is WeatherMetricItem.Precipitation,
        is WeatherMetricItem.Pollen,
        is WeatherMetricItem.Sun,
        -> Unit
    }
}

@Composable
private fun TrendLine(
    values: List<Double?>,
    minSpan: Double,
    zeroBased: Boolean,
    palette: AtmospherePalette,
    surface: Color,
    reveal: () -> Float,
) {
    val known = values.filterNotNull()
    if (known.size < 2) return
    val scale = remember(values) {
        ChartMath.niceScale(known.min(), known.max(), minSpan = minSpan, zeroBased = zeroBased)
    }
    SparkLine(
        values = values,
        scale = scale,
        color = palette.chartPrimary,
        nowColor = palette.onCardPrimary,
        surface = surface,
        reveal = reveal,
    )
}

/** Keeps numbers dominant and lets their units recede: "**8** h **51** min". */
fun valueWithQuietUnit(text: String, unitStyle: TextStyle): AnnotatedString {
    if (text.none(Char::isDigit)) return AnnotatedString(text)
    val quiet = SpanStyle(fontSize = unitStyle.fontSize, fontWeight = FontWeight.Medium)
    return buildAnnotatedString {
        text.split(' ').forEachIndexed { index, word ->
            // The dash of a range belongs to the numbers around it.
            val isNumber = word == "–" || word.any(Char::isDigit)
            if (index > 0) withStyle(quiet) { append(' ') }
            if (isNumber) append(word) else withStyle(quiet) { append(word) }
        }
    }
}

private const val TRACK_ALPHA = 0.24f
private const val MIN_RAIN_SCALE_MM = 2.0
private const val MIN_PRESSURE_SPAN_HPA = 8.0
private const val MIN_VISIBILITY_SPAN_M = 10_000.0
private const val STRONG_TRACK_ALPHA = 0.5f
private const val AXIS_LABELS = 4
private const val HOURS_PER_DAY = 24
