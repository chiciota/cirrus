package io.github.chiciota.cirrus.ui.home

import android.provider.Settings
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.model.TemperatureUnit
import io.github.chiciota.cirrus.ui.components.AlertTriangleIcon
import io.github.chiciota.cirrus.ui.components.AtmosphericBackdrop
import io.github.chiciota.cirrus.ui.components.OfflineCloudIcon
import io.github.chiciota.cirrus.ui.components.RefreshIcon
import io.github.chiciota.cirrus.ui.components.SummaryFormatter
import io.github.chiciota.cirrus.ui.components.TemperatureRangeBar
import io.github.chiciota.cirrus.ui.components.WeatherConditionIcon
import io.github.chiciota.cirrus.ui.components.WmoWeatherResources
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalAtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalIsDarkTheme
import io.github.chiciota.cirrus.ui.theme.WeatherGradients
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onRefresh: () -> Unit,
    onAddDefaultPlace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAtmospherePalette.current
    val darkTheme = LocalIsDarkTheme.current

    AtmosphericBackdrop(
        palette = palette,
        modifier = modifier,
    ) {
        when (uiState) {
            HomeUiState.Empty -> EmptyCityState(
                palette = palette,
                onAddDefaultPlace = onAddDefaultPlace,
            )

            is HomeUiState.Loading -> LoadingWeatherState(
                cityName = uiState.cityName,
                palette = palette,
            )

            is HomeUiState.Error -> ErrorWeatherState(
                cityName = uiState.cityName,
                palette = palette,
                onRetry = onRefresh,
            )

            is HomeUiState.Content -> WeatherContentState(
                content = uiState,
                palette = palette,
                darkTheme = darkTheme,
                onRefresh = onRefresh,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeatherContentState(
    content: HomeUiState.Content,
    palette: AtmospherePalette,
    darkTheme: Boolean,
    onRefresh: () -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = content.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // 1. City header (+ offline badge when offline)
            item(key = "city_header") {
                CityHeaderSection(
                    cityName = content.place.name,
                    weatherCode = content.currentWeatherCode,
                    isOffline = content.isOffline,
                    updatedTimeLabel = content.updatedTimeLabel,
                    palette = palette,
                    onRefresh = onRefresh,
                )
            }

            // 2. Official alert banner — shown ONLY when active
            if (content.activeAlert != null) {
                item(key = "alert_banner") {
                    WeatherAlertBanner(
                        alert = content.activeAlert,
                        darkTheme = darkTheme,
                    )
                }
            }

            // 3. Hero temperature block
            item(key = "hero_temp") {
                HeroTemperatureSection(
                    currentTempC = content.currentTemperatureC,
                    apparentTempC = content.apparentTemperatureC,
                    todayHighC = content.todayHighC,
                    todayLowC = content.todayLowC,
                    weatherCode = content.currentWeatherCode,
                    isDay = content.isDay,
                    palette = palette,
                )
            }

            // 4. Morning one-line summary
            item(key = "one_line_summary") {
                SummaryHighlightCard(
                    content = content,
                    palette = palette,
                )
            }

            // 5. Next 24 hours
            if (content.hourly.isNotEmpty()) {
                item(key = "hourly_24h") {
                    HourlyForecastSection(
                        items = content.hourly,
                        palette = palette,
                    )
                }
            }

            // 6. Daily forecast
            if (content.daily.isNotEmpty()) {
                item(key = "daily_list") {
                    DailyForecastSection(
                        items = content.daily,
                        palette = palette,
                    )
                }
            }

            // 7. 2-column detail metric cards
            if (content.metrics.isNotEmpty()) {
                item(key = "metric_cards") {
                    MetricCardsSection(
                        metrics = content.metrics,
                        palette = palette,
                    )
                }
            }
        }
    }
}

@Composable
private fun CityHeaderSection(
    cityName: String,
    weatherCode: Int?,
    isOffline: Boolean,
    updatedTimeLabel: String,
    palette: AtmospherePalette,
    onRefresh: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = cityName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.onBackdropPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(WmoWeatherResources.descriptionRes(weatherCode)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onBackdropSecondary,
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.size(48.dp),
            ) {
                val cd = stringResource(R.string.home_refresh_cd)
                RefreshIcon(
                    tint = palette.onBackdropPrimary,
                    modifier = Modifier.semantics { contentDescription = cd },
                )
            }
        }

        if (isOffline) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.cardSurface,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onRefresh),
            ) {
                Text(
                    text = stringResource(R.string.home_offline_updated, updatedTimeLabel),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.onCardSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun WeatherAlertBanner(
    alert: AlertBannerUiModel,
    darkTheme: Boolean,
) {
    val colors = WeatherGradients.alertColors(alert.severityLevel, darkTheme)
    val levelLabel = when {
        alert.severityLevel >= 4 -> stringResource(R.string.alert_code_red)
        alert.severityLevel == 3 -> stringResource(R.string.alert_code_orange)
        else -> stringResource(R.string.alert_code_yellow)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.container,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            AlertTriangleIcon(
                tint = colors.content,
                modifier = Modifier.padding(top = 2.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colors.badge,
                ) {
                    Text(
                        text = levelLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onBadge,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = alert.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.content,
                )
                Text(
                    text = stringResource(
                        R.string.alert_meta_separator,
                        alert.countyName,
                        alert.timeWindow,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.content,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroTemperatureSection(
    currentTempC: Double?,
    apparentTempC: Double?,
    todayHighC: Double?,
    todayLowC: Double?,
    weatherCode: Int?,
    isDay: Boolean,
    palette: AtmospherePalette,
) {
    val fontScale = LocalDensity.current.fontScale
    val heroText = currentTempC?.let {
        stringResource(R.string.temp_degree_value, it.roundToInt())
    } ?: "--"

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            WeatherConditionIcon(
                weatherCode = weatherCode,
                isDay = isDay,
                tint = palette.onBackdropPrimary,
                accentTint = palette.accent,
                size = if (fontScale >= 1.6f) 44.dp else 56.dp,
            )
            Text(
                text = heroText,
                style = if (fontScale >= 1.6f) {
                    MaterialTheme.typography.displaySmall
                } else {
                    MaterialTheme.typography.displayLarge
                },
                color = palette.onBackdropPrimary,
                maxLines = 1,
                softWrap = false,
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (apparentTempC != null) {
                val feels = stringResource(R.string.temp_degree_value, apparentTempC.roundToInt())
                Text(
                    text = stringResource(R.string.home_feels_like, feels),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onBackdropSecondary,
                )
            }
            if (todayHighC != null) {
                val high = stringResource(R.string.temp_degree_value, todayHighC.roundToInt())
                Text(
                    text = stringResource(R.string.home_high_short, high),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onBackdropSecondary,
                )
            }
            if (todayLowC != null) {
                val low = stringResource(R.string.temp_degree_value, todayLowC.roundToInt())
                Text(
                    text = stringResource(R.string.home_low_short, low),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onBackdropSecondary,
                )
            }
        }
    }
}

@Composable
private fun SummaryHighlightCard(
    content: HomeUiState.Content,
    palette: AtmospherePalette,
) {
    val context = LocalContext.current
    val summaryText = remember(content.summary, context) {
        SummaryFormatter.format(
            context = context,
            summary = content.summary,
            temperatureUnit = TemperatureUnit.CELSIUS,
        )
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.accent),
            )
            Text(
                text = summaryText,
                style = MaterialTheme.typography.titleMedium,
                color = palette.onCardPrimary,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun HourlyForecastSection(
    items: List<HourlyForecastItem>,
    palette: AtmospherePalette,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.home_section_hourly),
            style = MaterialTheme.typography.titleSmall,
            color = palette.onBackdropSecondary,
        )
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.cardSurface,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(items = items, key = { it.epochSeconds }) { item ->
                    HourlyColumnItem(item = item, palette = palette)
                }
            }
        }
    }
}

@Composable
private fun HourlyColumnItem(
    item: HourlyForecastItem,
    palette: AtmospherePalette,
) {
    val timeLabel = if (item.isNow) {
        stringResource(R.string.home_now)
    } else {
        stringResource(R.string.summary_hour_format, item.hourOfDay)
    }
    val tempLabel = item.temperatureC?.let {
        stringResource(R.string.temp_degree_value, it.roundToInt())
    } ?: "--"

    Column(
        modifier = Modifier
            .widthIn(min = 60.dp)
            .padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = timeLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (item.isNow) FontWeight.SemiBold else FontWeight.Medium,
            color = if (item.isNow) palette.accent else palette.onCardSecondary,
            maxLines = 1,
            softWrap = false,
        )
        WeatherConditionIcon(
            weatherCode = item.weatherCode,
            isDay = item.isDay,
            tint = palette.onCardPrimary,
            accentTint = palette.accent,
            size = 24.dp,
        )
        val precip = item.precipitationProbabilityPercent
        if (precip != null && precip >= 20) {
            Text(
                text = stringResource(R.string.unit_percent_value, precip),
                style = MaterialTheme.typography.labelSmall,
                color = palette.accent,
                maxLines = 1,
                softWrap = false,
            )
        } else {
            Spacer(modifier = Modifier.height(15.dp))
        }
        Text(
            text = tempLabel,
            style = MaterialTheme.typography.titleMedium,
            color = palette.onCardPrimary,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun DailyForecastSection(
    items: List<DailyForecastItem>,
    palette: AtmospherePalette,
) {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ENGLISH
    val fontScale = LocalDensity.current.fontScale

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.home_section_daily),
            style = MaterialTheme.typography.titleSmall,
            color = palette.onBackdropSecondary,
        )
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.cardSurface,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stacked = fontScale >= 1.45f || maxWidth < 310.dp
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    items.forEachIndexed { index, item ->
                        DailyRowItem(
                            item = item,
                            locale = locale,
                            palette = palette,
                            stacked = stacked,
                        )
                        if (index < items.lastIndex) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = palette.cardBorder,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyRowItem(
    item: DailyForecastItem,
    locale: Locale,
    palette: AtmospherePalette,
    stacked: Boolean,
) {
    val dayLabel = if (item.isToday) {
        stringResource(R.string.home_today)
    } else {
        formatShortDayName(item.dateIso, locale)
    }
    val minLabel = item.minTempC?.let {
        stringResource(R.string.temp_degree_value, it.roundToInt())
    } ?: "--"
    val maxLabel = item.maxTempC?.let {
        stringResource(R.string.temp_degree_value, it.roundToInt())
    } ?: "--"
    val precip = item.precipitationProbabilityMaxPercent

    if (stacked) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = dayLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onCardPrimary,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (precip != null && precip >= 20) {
                        Text(
                            text = stringResource(R.string.unit_percent_value, precip),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accent,
                        )
                    }
                    WeatherConditionIcon(
                        weatherCode = item.weatherCode,
                        isDay = true,
                        tint = palette.onCardPrimary,
                        accentTint = palette.accent,
                        size = 24.dp,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = minLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onCardSecondary,
                )
                TemperatureRangeBar(
                    dayMin = item.minTempC,
                    dayMax = item.maxTempC,
                    weekMin = item.weekMinC,
                    weekMax = item.weekMaxC,
                    trackColor = palette.cardBorder,
                    fillColor = palette.accent,
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp),
                )
                Text(
                    text = maxLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onCardPrimary,
                )
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = dayLabel,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (item.isToday) FontWeight.SemiBold else FontWeight.Normal,
                color = palette.onCardPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(64.dp),
            )
            WeatherConditionIcon(
                weatherCode = item.weatherCode,
                isDay = true,
                tint = palette.onCardPrimary,
                accentTint = palette.accent,
                size = 22.dp,
            )
            Box(
                modifier = Modifier.width(36.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (precip != null && precip >= 20) {
                    Text(
                        text = stringResource(R.string.unit_percent_value, precip),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        maxLines = 1,
                    )
                }
            }
            Text(
                text = minLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onCardSecondary,
                textAlign = TextAlign.End,
                modifier = Modifier.width(34.dp),
            )
            TemperatureRangeBar(
                dayMin = item.minTempC,
                dayMax = item.maxTempC,
                weekMin = item.weekMinC,
                weekMax = item.weekMaxC,
                trackColor = palette.cardBorder,
                fillColor = palette.accent,
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp),
            )
            Text(
                text = maxLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.onCardPrimary,
                textAlign = TextAlign.End,
                modifier = Modifier.width(34.dp),
            )
        }
    }
}

@Composable
private fun MetricCardsSection(
    metrics: List<WeatherMetricItem>,
    palette: AtmospherePalette,
) {
    val fontScale = LocalDensity.current.fontScale

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.home_section_details),
            style = MaterialTheme.typography.titleSmall,
            color = palette.onBackdropSecondary,
        )
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val singleColumn = maxWidth < 300.dp && fontScale >= 1.8f
            if (singleColumn) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    metrics.forEach { metric ->
                        MetricCard(
                            metric = metric,
                            palette = palette,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    metrics.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEach { metric ->
                                MetricCard(
                                    metric = metric,
                                    palette = palette,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    metric: WeatherMetricItem,
    palette: AtmospherePalette,
    modifier: Modifier = Modifier,
) {
    val (title, primaryValue, secondaryValue) = when (metric) {
        is WeatherMetricItem.Wind -> Triple(
            stringResource(R.string.metric_wind),
            stringResource(R.string.unit_kmh_value, metric.speedKmh.roundToInt()),
            metric.gustsKmh?.let { gusts ->
                stringResource(
                    R.string.metric_wind_gusts,
                    stringResource(R.string.unit_kmh_value, gusts.roundToInt()),
                )
            },
        )

        is WeatherMetricItem.Humidity -> Triple(
            stringResource(R.string.metric_humidity),
            stringResource(R.string.unit_percent_value, metric.percent),
            metric.dewPointC?.let { dew ->
                stringResource(
                    R.string.metric_dew_point,
                    stringResource(R.string.temp_degree_value, dew.roundToInt()),
                )
            },
        )

        is WeatherMetricItem.Uv -> Triple(
            stringResource(R.string.metric_uv),
            metric.index.roundToInt().toString(),
            uvLevelLabel(metric.index),
        )

        is WeatherMetricItem.Pressure -> Triple(
            stringResource(R.string.metric_pressure),
            stringResource(R.string.unit_hpa_value, metric.hpa.roundToInt()),
            null,
        )

        is WeatherMetricItem.Visibility -> Triple(
            stringResource(R.string.metric_visibility),
            if (metric.meters >= 1_000.0) {
                stringResource(R.string.unit_km_value, metric.meters / 1_000.0)
            } else {
                stringResource(R.string.unit_m_value, metric.meters.roundToInt())
            },
            null,
        )

        is WeatherMetricItem.Precipitation -> Triple(
            stringResource(R.string.metric_precipitation),
            stringResource(R.string.unit_mm_value, metric.todayTotalMm),
            metric.maxProbabilityPercent?.let { prob ->
                stringResource(R.string.metric_precipitation_chance, prob)
            },
        )

        is WeatherMetricItem.Sun -> Triple(
            stringResource(R.string.metric_sun),
            stringResource(R.string.metric_sunrise, metric.sunriseTime),
            stringResource(R.string.metric_sunset, metric.sunsetTime),
        )

        is WeatherMetricItem.AirQuality -> Triple(
            stringResource(R.string.metric_air_quality),
            stringResource(R.string.metric_aqi_value, metric.europeanAqi),
            aqiLevelLabel(metric.europeanAqi),
        )
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = palette.onCardSecondary,
            )
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.titleLarge,
                color = palette.onCardPrimary,
            )
            if (secondaryValue != null) {
                Text(
                    text = secondaryValue,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onCardSecondary,
                )
            }
        }
    }
}

@Composable
private fun uvLevelLabel(uvIndex: Double): String = when {
    uvIndex < 3.0 -> stringResource(R.string.metric_uv_low)
    uvIndex < 6.0 -> stringResource(R.string.metric_uv_moderate)
    uvIndex < 8.0 -> stringResource(R.string.metric_uv_high)
    uvIndex < 11.0 -> stringResource(R.string.metric_uv_very_high)
    else -> stringResource(R.string.metric_uv_extreme)
}

@Composable
private fun aqiLevelLabel(europeanAqi: Int): String = when {
    europeanAqi <= 20 -> stringResource(R.string.metric_aqi_good)
    europeanAqi <= 40 -> stringResource(R.string.metric_aqi_fair)
    europeanAqi <= 60 -> stringResource(R.string.metric_aqi_moderate)
    europeanAqi <= 80 -> stringResource(R.string.metric_aqi_poor)
    europeanAqi <= 100 -> stringResource(R.string.metric_aqi_very_poor)
    else -> stringResource(R.string.metric_aqi_extremely_poor)
}

@Composable
private fun LoadingWeatherState(
    cityName: String,
    palette: AtmospherePalette,
) {
    val context = LocalContext.current
    val reduceMotion = remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }

    val pulseAlpha = if (reduceMotion) {
        0.55f
    } else {
        val transition = rememberInfiniteTransition(label = "loadingPulse")
        val alpha by transition.animateFloat(
            initialValue = 0.42f,
            targetValue = 0.78f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "skeletonAlpha",
        )
        alpha
    }

    val loadingCd = stringResource(R.string.home_loading_cd)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .semantics { contentDescription = loadingCd },
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            text = cityName,
            style = MaterialTheme.typography.headlineMedium,
            color = palette.onBackdropPrimary,
        )
        SkeletonBlock(
            color = palette.cardSurface,
            alpha = pulseAlpha,
            modifier = Modifier
                .width(160.dp)
                .height(76.dp),
        )
        SkeletonBlock(
            color = palette.cardSurface,
            alpha = pulseAlpha,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
        )
        SkeletonBlock(
            color = palette.cardSurface,
            alpha = pulseAlpha,
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SkeletonBlock(
                color = palette.cardSurface,
                alpha = pulseAlpha,
                modifier = Modifier
                    .weight(1f)
                    .height(104.dp),
            )
            SkeletonBlock(
                color = palette.cardSurface,
                alpha = pulseAlpha,
                modifier = Modifier
                    .weight(1f)
                    .height(104.dp),
            )
        }
    }
}

@Composable
private fun SkeletonBlock(
    color: Color,
    alpha: Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            .clip(RoundedCornerShape(20.dp))
            .background(color),
    )
}

@Composable
private fun ErrorWeatherState(
    cityName: String,
    palette: AtmospherePalette,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OfflineCloudIcon(tint = palette.onBackdropPrimary)
        Text(
            text = cityName,
            style = MaterialTheme.typography.labelLarge,
            color = palette.onBackdropSecondary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.home_error_title),
            style = MaterialTheme.typography.titleLarge,
            color = palette.onBackdropPrimary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.home_error_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.onBackdropSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = if (LocalIsDarkTheme.current) Color(0xFF0A141E) else Color.White,
            ),
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(text = stringResource(R.string.action_retry))
        }
    }
}

@Composable
private fun EmptyCityState(
    palette: AtmospherePalette,
    onAddDefaultPlace: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        WeatherConditionIcon(
            weatherCode = 2,
            isDay = true,
            tint = palette.onBackdropPrimary,
            accentTint = palette.accent,
            size = 56.dp,
        )
        Text(
            text = stringResource(R.string.home_empty_title),
            style = MaterialTheme.typography.headlineMedium,
            color = palette.onBackdropPrimary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.home_empty_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = palette.onBackdropSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Button(
            onClick = onAddDefaultPlace,
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = if (LocalIsDarkTheme.current) Color(0xFF0A141E) else Color.White,
            ),
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(text = stringResource(R.string.home_empty_add_bucharest))
        }
    }
}

private fun formatShortDayName(dateIso: String, locale: Locale): String = try {
    val name = LocalDate.parse(dateIso).dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
    name.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString() }
} catch (_: Exception) {
    dateIso
}
