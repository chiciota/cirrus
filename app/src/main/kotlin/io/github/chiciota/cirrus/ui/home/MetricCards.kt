package io.github.chiciota.cirrus.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.ChartMath
import io.github.chiciota.cirrus.domain.model.MetricKind
import io.github.chiciota.cirrus.domain.model.SunDay
import io.github.chiciota.cirrus.ui.components.LevelMeter
import io.github.chiciota.cirrus.ui.components.MetricIcon
import io.github.chiciota.cirrus.ui.components.MoonDisc
import io.github.chiciota.cirrus.ui.components.SparkBars
import io.github.chiciota.cirrus.ui.components.SparkLine
import io.github.chiciota.cirrus.ui.components.SunPath
import io.github.chiciota.cirrus.ui.components.WeatherFormatter
import io.github.chiciota.cirrus.ui.components.WindDial
import io.github.chiciota.cirrus.ui.components.pressScale
import io.github.chiciota.cirrus.ui.components.rememberRevealOnce
import io.github.chiciota.cirrus.ui.components.sharedPanel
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
    reveal: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val title = formatter.metricTitle(metric.kind)
    val (value, note) = metricTexts(metric, formatter)
    val spoken = listOfNotNull(title, value, note?.replace("\n", ", ")).joinToString()

    Surface(
        shape = MetricCardShape,
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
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
        Column(
            modifier = Modifier
                .heightIn(min = 132.dp)
                .padding(16.dp),
        ) {
            MetricHeader(
                kind = metric.kind,
                title = title,
                palette = palette,
            )
            Spacer(modifier = Modifier.height(10.dp))
            when (metric) {
                is WeatherMetricItem.Wind, is WeatherMetricItem.Moon -> Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetricValue(metric, value, note, palette, Modifier.weight(1f))
                    Box(modifier = Modifier.align(Alignment.CenterVertically)) {
                        MetricVisual(metric, palette, reveal)
                    }
                }

                else -> {
                    MetricValue(metric, value, note, palette)
                    Spacer(modifier = Modifier.weight(1f).heightIn(min = 14.dp))
                    MetricVisual(metric, palette, reveal)
                }
            }
        }
    }
}

@Composable
fun MetricHeader(
    kind: MetricKind,
    title: String,
    palette: AtmospherePalette,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MetricIcon(kind = kind, tint = palette.accent)
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = palette.onCardSecondary,
        )
    }
}

@Composable
private fun MetricValue(
    metric: WeatherMetricItem,
    value: String,
    note: String?,
    palette: AtmospherePalette,
    modifier: Modifier = Modifier,
) {
    val valueStyle = if (metric is WeatherMetricItem.Moon) {
        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
    } else {
        MaterialTheme.typography.headlineSmall
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = if (metric is WeatherMetricItem.Moon) {
                AnnotatedString(value)
            } else {
                valueWithQuietUnit(value, MaterialTheme.typography.bodyMedium)
            },
            style = valueStyle,
            color = palette.onCardPrimary,
        )
        if (note != null) {
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = palette.onCardSecondary,
            )
        }
    }
}

/** Headline and supporting line of a card. */
@Composable
private fun metricTexts(
    metric: WeatherMetricItem,
    formatter: WeatherFormatter,
): Pair<String, String?> = when (metric) {
    is WeatherMetricItem.Precipitation -> Pair(
        formatter.millimeters(metric.todayTotalMm),
        metric.maxProbabilityPercent?.let { stringResource(R.string.metric_precipitation_chance, it) },
    )

    is WeatherMetricItem.Wind -> Pair(
        formatter.wind(metric.speedKmh),
        listOfNotNull(
            metric.directionDegrees?.let(formatter::windFrom),
            metric.gustsKmh?.let { stringResource(R.string.metric_wind_gusts, formatter.wind(it)) },
        ).takeIf { it.isNotEmpty() }?.joinToString("\n"),
    )

    is WeatherMetricItem.Uv -> Pair(
        metric.index.roundToInt().toString(),
        formatter.uvLevel(metric.index),
    )

    is WeatherMetricItem.AirQuality -> Pair(
        metric.europeanAqi.toString(),
        formatter.aqiLevel(metric.europeanAqi),
    )

    is WeatherMetricItem.Humidity -> Pair(
        formatter.percent(metric.percent),
        metric.dewPointC?.let {
            stringResource(R.string.metric_dew_point, formatter.temperature(it))
        },
    )

    is WeatherMetricItem.Pressure -> Pair(
        formatter.pressure(metric.hpa),
        metric.tendency?.let(formatter::tendency),
    )

    is WeatherMetricItem.Visibility -> Pair(formatter.visibility(metric.meters), null)

    is WeatherMetricItem.Pollen -> Pair(
        metric.grainsPerCubicMeter.roundToInt().toString(),
        if (metric.grainsPerCubicMeter > 0.0) {
            stringResource(R.string.metric_pollen_dominant, formatter.seriesName(metric.dominant))
        } else {
            stringResource(R.string.metric_pollen_unit)
        },
    )

    is WeatherMetricItem.Sun -> when (metric.day) {
        SunDay.PolarDay -> stringResource(R.string.sun_polar_day) to
            stringResource(R.string.sun_polar_day_note)

        SunDay.PolarNight -> stringResource(R.string.sun_polar_night) to
            stringResource(R.string.sun_polar_night_note)

        is SunDay.Regular -> {
            val next = metric.nextEvent
            when {
                next == null -> metric.sunsetTime.orEmpty() to stringResource(R.string.sun_sunset)
                next.isSunrise -> next.time to stringResource(R.string.sun_sunrise)
                else -> next.time to stringResource(R.string.sun_sunset)
            }
        }
    }

    is WeatherMetricItem.Moon -> Pair(
        formatter.lunarPhase(metric.info.phase),
        stringResource(
            R.string.metric_moon_illuminated,
            (metric.info.illuminatedFraction * 100).roundToInt(),
        ),
    )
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
        is WeatherMetricItem.Precipitation -> SparkBars(
            values = metric.next24HoursMm,
            scaleMax = maxOf(metric.next24HoursMm.filterNotNull().maxOrNull() ?: 0.0, MIN_RAIN_SCALE_MM),
            color = palette.chartPrimary,
            trackColor = track,
            reveal = reveal,
        )

        is WeatherMetricItem.Wind -> metric.directionDegrees?.let { degrees ->
            WindDial(
                fromDegrees = { degrees.toFloat() },
                color = palette.accent,
                trackColor = track,
                reveal = reveal,
            )
        }

        is WeatherMetricItem.Uv -> LevelMeter(
            fraction = (metric.index / UV_SCALE_MAX).toFloat(),
            color = palette.chartPrimary,
            trackColor = track,
            reveal = reveal,
        )

        is WeatherMetricItem.AirQuality -> LevelMeter(
            fraction = metric.europeanAqi / AQI_SCALE_MAX,
            color = palette.chartPrimary,
            trackColor = track,
            reveal = reveal,
        )

        is WeatherMetricItem.Humidity -> LevelMeter(
            fraction = metric.percent / 100f,
            color = palette.chartPrimary,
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

        is WeatherMetricItem.Pollen -> Unit

        is WeatherMetricItem.Sun -> if (metric.day is SunDay.Regular) {
            SunPath(
                progress = metric.daylightProgress,
                color = palette.chartSecondary,
                trackColor = track,
                surface = surface,
                reveal = reveal,
            )
        }

        is WeatherMetricItem.Moon -> MoonDisc(
            phaseAngleDegrees = metric.info.phaseAngleDegrees,
            isSouthernHemisphere = metric.isSouthernHemisphere,
            litColor = palette.moonLit,
            shadowColor = palette.moonShadow,
        )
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
            val isNumber = word.any(Char::isDigit)
            if (index > 0) withStyle(quiet) { append(' ') }
            if (isNumber) append(word) else withStyle(quiet) { append(word) }
        }
    }
}

private const val TRACK_ALPHA = 0.24f
private const val MIN_RAIN_SCALE_MM = 2.0
private const val MIN_PRESSURE_SPAN_HPA = 8.0
private const val MIN_VISIBILITY_SPAN_M = 10_000.0
private const val UV_SCALE_MAX = 11.0
private const val AQI_SCALE_MAX = 100f
