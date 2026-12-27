package io.github.chiciota.cirrus.ui.home

import android.Manifest
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import io.github.chiciota.cirrus.domain.UnitConversions
import io.github.chiciota.cirrus.domain.model.AppSettings
import io.github.chiciota.cirrus.domain.model.PressureUnit
import io.github.chiciota.cirrus.domain.model.TemperatureUnit
import io.github.chiciota.cirrus.domain.model.WeatherAtmosphere
import io.github.chiciota.cirrus.domain.model.WindSpeedUnit
import io.github.chiciota.cirrus.ui.components.AlertTriangleIcon
import io.github.chiciota.cirrus.ui.components.AtmosphericBackdrop
import io.github.chiciota.cirrus.ui.components.LocationPinIcon
import io.github.chiciota.cirrus.ui.components.OfflineCloudIcon
import io.github.chiciota.cirrus.ui.components.PlacesListIcon
import io.github.chiciota.cirrus.ui.components.RefreshIcon
import io.github.chiciota.cirrus.ui.components.SettingsGearIcon
import io.github.chiciota.cirrus.ui.components.SummaryFormatter
import io.github.chiciota.cirrus.ui.components.TemperatureRangeBar
import io.github.chiciota.cirrus.ui.components.WeatherConditionIcon
import io.github.chiciota.cirrus.ui.components.WmoWeatherResources
import io.github.chiciota.cirrus.ui.places.LocationErrorKind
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
    screenState: HomeScreenState,
    onRefreshPlace: (Long) -> Unit,
    onOpenPlaces: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestCurrentLocation: (fallbackName: String) -> Unit,
    onLocationPermissionDenied: () -> Unit,
    onDismissLocationNotice: () -> Unit,
    onConsumeSelectedPlace: () -> Unit,
    onVisibleAtmosphereChanged: (WeatherAtmosphere?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAtmospherePalette.current
    val darkTheme = LocalIsDarkTheme.current
    val fallbackLocationName = stringResource(R.string.location_current_fallback)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onRequestCurrentLocation(fallbackLocationName)
        } else {
            onLocationPermissionDenied()
        }
    }

    if (screenState.pages.isEmpty()) {
        LaunchedEffect(Unit) { onVisibleAtmosphereChanged(null) }
        AtmosphericBackdrop(palette = palette, modifier = modifier) {
            EmptyCityState(
                palette = palette,
                isLocating = screenState.isLocating,
                locationNotice = screenState.locationNotice,
                onSearchCity = onOpenPlaces,
                onOpenSettings = onOpenSettings,
                onUseCurrentLocation = {
                    permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                },
            )
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { screenState.pages.size })

    LaunchedEffect(screenState.selectedPlaceId, screenState.pages) {
        val targetId = screenState.selectedPlaceId ?: return@LaunchedEffect
        val targetIndex = screenState.pages.indexOfFirst { it.place.id == targetId }
        if (targetIndex >= 0) {
            pagerState.animateScrollToPage(targetIndex)
            onConsumeSelectedPlace()
        }
    }

    val currentPageIndex = pagerState.currentPage.coerceIn(0, screenState.pages.lastIndex)
    val currentPage = screenState.pages[currentPageIndex]
    val visibleAtmosphere = (currentPage as? PlaceWeatherPage.Ready)?.content?.atmosphere
    LaunchedEffect(visibleAtmosphere) {
        onVisibleAtmosphereChanged(visibleAtmosphere)
    }

    AtmosphericBackdrop(palette = palette, modifier = modifier) {
        HorizontalPager(
            state = pagerState,
            key = { index -> screenState.pages[index].place.id },
            modifier = Modifier.fillMaxSize(),
        ) { pageIndex ->
            when (val page = screenState.pages[pageIndex]) {
                is PlaceWeatherPage.Loading -> LoadingWeatherState(
                    cityName = page.place.name,
                    palette = palette,
                    onOpenPlaces = onOpenPlaces,
                    onOpenSettings = onOpenSettings,
                )

                is PlaceWeatherPage.Error -> ErrorWeatherState(
                    cityName = page.place.name,
                    palette = palette,
                    onRetry = { onRefreshPlace(page.place.id) },
                    onOpenPlaces = onOpenPlaces,
                    onOpenSettings = onOpenSettings,
                )

                is PlaceWeatherPage.Ready -> WeatherContentState(
                    content = page.content,
                    settings = screenState.settings,
                    pageCount = screenState.pages.size,
                    currentPageIndex = pageIndex,
                    locationNotice = screenState.locationNotice,
                    palette = palette,
                    darkTheme = darkTheme,
                    onRefresh = { onRefreshPlace(page.place.id) },
                    onOpenPlaces = onOpenPlaces,
                    onOpenSettings = onOpenSettings,
                    onDismissLocationNotice = onDismissLocationNotice,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeatherContentState(
    content: HomeUiState.Content,
    settings: AppSettings,
    pageCount: Int,
    currentPageIndex: Int,
    locationNotice: LocationErrorKind?,
    palette: AtmospherePalette,
    darkTheme: Boolean,
    onRefresh: () -> Unit,
    onOpenPlaces: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissLocationNotice: () -> Unit,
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
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // 1. City header (+ pager dots + offline badge + optional non-blocking location notice)
            item(key = "city_header") {
                CityHeaderSection(
                    cityName = content.place.name,
                    isCurrentLocation = content.place.isCurrentLocation,
                    weatherCode = content.currentWeatherCode,
                    isOffline = content.isOffline,
                    updatedTimeLabel = content.updatedTimeLabel,
                    pageCount = pageCount,
                    currentPageIndex = currentPageIndex,
                    locationNotice = locationNotice,
                    palette = palette,
                    onRefresh = onRefresh,
                    onOpenPlaces = onOpenPlaces,
                    onOpenSettings = onOpenSettings,
                    onDismissLocationNotice = onDismissLocationNotice,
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
                    temperatureUnit = settings.temperatureUnit,
                    palette = palette,
                )
            }

            // 4. Morning one-line summary
            item(key = "one_line_summary") {
                SummaryHighlightCard(
                    content = content,
                    temperatureUnit = settings.temperatureUnit,
                    palette = palette,
                )
            }

            // 5. Next 24 hours
            if (content.hourly.isNotEmpty()) {
                item(key = "hourly_24h") {
                    HourlyForecastSection(
                        items = content.hourly,
                        temperatureUnit = settings.temperatureUnit,
                        palette = palette,
                    )
                }
            }

            // 6. Daily forecast
            if (content.daily.isNotEmpty()) {
                item(key = "daily_list") {
                    DailyForecastSection(
                        items = content.daily,
                        temperatureUnit = settings.temperatureUnit,
                        palette = palette,
                    )
                }
            }

            // 7. 2-column detail metric cards
            if (content.metrics.isNotEmpty()) {
                item(key = "metric_cards") {
                    MetricCardsSection(
                        metrics = content.metrics,
                        settings = settings,
                        palette = palette,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopActionButtons(
    palette: AtmospherePalette,
    onOpenPlaces: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: (() -> Unit)? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onOpenPlaces, modifier = Modifier.size(48.dp)) {
            val cd = stringResource(R.string.home_places_cd)
            PlacesListIcon(
                tint = palette.onBackdropPrimary,
                modifier = Modifier.semantics { contentDescription = cd },
            )
        }
        if (onRefresh != null) {
            IconButton(onClick = onRefresh, modifier = Modifier.size(48.dp)) {
                val cd = stringResource(R.string.home_refresh_cd)
                RefreshIcon(
                    tint = palette.onBackdropPrimary,
                    modifier = Modifier.semantics { contentDescription = cd },
                )
            }
        }
        IconButton(onClick = onOpenSettings, modifier = Modifier.size(48.dp)) {
            val cd = stringResource(R.string.home_settings_cd)
            SettingsGearIcon(
                tint = palette.onBackdropPrimary,
                modifier = Modifier.semantics { contentDescription = cd },
            )
        }
    }
}

@Composable
private fun CityHeaderSection(
    cityName: String,
    isCurrentLocation: Boolean,
    weatherCode: Int?,
    isOffline: Boolean,
    updatedTimeLabel: String,
    pageCount: Int,
    currentPageIndex: Int,
    locationNotice: LocationErrorKind?,
    palette: AtmospherePalette,
    onRefresh: () -> Unit,
    onOpenPlaces: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissLocationNotice: () -> Unit,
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isCurrentLocation) {
                        LocationPinIcon(tint = palette.accent, size = 18.dp)
                    }
                    Text(
                        text = cityName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.onBackdropPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = stringResource(WmoWeatherResources.descriptionRes(weatherCode)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onBackdropSecondary,
                )
            }
            TopActionButtons(
                palette = palette,
                onOpenPlaces = onOpenPlaces,
                onOpenSettings = onOpenSettings,
                onRefresh = onRefresh,
            )
        }

        if (pageCount > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(pageCount) { index ->
                    val selected = index == currentPageIndex
                    Box(
                        modifier = Modifier
                            .size(if (selected) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) palette.accent else palette.onBackdropSecondary.copy(alpha = 0.4f),
                            ),
                    )
                }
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

        if (locationNotice != null) {
            LocationNoticeCard(
                errorKind = locationNotice,
                palette = palette,
                onSearchManual = {
                    onDismissLocationNotice()
                    onOpenPlaces()
                },
            )
        }
    }
}

@Composable
private fun LocationNoticeCard(
    errorKind: LocationErrorKind,
    palette: AtmospherePalette,
    onSearchManual: () -> Unit,
) {
    val msgRes = when (errorKind) {
        LocationErrorKind.PERMISSION_DENIED -> R.string.location_permission_denied
        LocationErrorKind.LOCATION_DISABLED -> R.string.location_disabled
        LocationErrorKind.UNAVAILABLE -> R.string.location_unavailable
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(msgRes),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onCardSecondary,
            )
            TextButton(
                onClick = onSearchManual,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.action_search_city),
                    color = palette.accent,
                    style = MaterialTheme.typography.labelLarge,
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
    temperatureUnit: TemperatureUnit,
    palette: AtmospherePalette,
) {
    val fontScale = LocalDensity.current.fontScale
    val heroText = formatTempOrDash(currentTempC, temperatureUnit)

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
                Text(
                    text = stringResource(
                        R.string.home_feels_like,
                        formatTempOrDash(apparentTempC, temperatureUnit),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onBackdropSecondary,
                )
            }
            if (todayHighC != null) {
                Text(
                    text = stringResource(
                        R.string.home_high_short,
                        formatTempOrDash(todayHighC, temperatureUnit),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onBackdropSecondary,
                )
            }
            if (todayLowC != null) {
                Text(
                    text = stringResource(
                        R.string.home_low_short,
                        formatTempOrDash(todayLowC, temperatureUnit),
                    ),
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
    temperatureUnit: TemperatureUnit,
    palette: AtmospherePalette,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ENGLISH
    val summaryText = remember(content.summary, temperatureUnit, locale, context) {
        SummaryFormatter.format(
            context = context,
            summary = content.summary,
            temperatureUnit = temperatureUnit,
            locale = locale,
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
    temperatureUnit: TemperatureUnit,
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
                    HourlyColumnItem(
                        item = item,
                        temperatureUnit = temperatureUnit,
                        palette = palette,
                    )
                }
            }
        }
    }
}

@Composable
private fun HourlyColumnItem(
    item: HourlyForecastItem,
    temperatureUnit: TemperatureUnit,
    palette: AtmospherePalette,
) {
    val timeLabel = if (item.isNow) {
        stringResource(R.string.home_now)
    } else {
        stringResource(R.string.summary_hour_format, item.hourOfDay)
    }
    val tempLabel = formatTempOrDash(item.temperatureC, temperatureUnit)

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
    temperatureUnit: TemperatureUnit,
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
                            temperatureUnit = temperatureUnit,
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
    temperatureUnit: TemperatureUnit,
    locale: Locale,
    palette: AtmospherePalette,
    stacked: Boolean,
) {
    val dayLabel = if (item.isToday) {
        stringResource(R.string.home_today)
    } else {
        formatShortDayName(item.dateIso, locale)
    }
    val minLabel = formatTempOrDash(item.minTempC, temperatureUnit)
    val maxLabel = formatTempOrDash(item.maxTempC, temperatureUnit)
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
                modifier = Modifier.width(36.dp),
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
                modifier = Modifier.width(36.dp),
            )
        }
    }
}

@Composable
private fun MetricCardsSection(
    metrics: List<WeatherMetricItem>,
    settings: AppSettings,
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
                            settings = settings,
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
                                    settings = settings,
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
    settings: AppSettings,
    palette: AtmospherePalette,
    modifier: Modifier = Modifier,
) {
    val (title, primaryValue, secondaryValue) = when (metric) {
        is WeatherMetricItem.Wind -> Triple(
            stringResource(R.string.metric_wind),
            formatWindSpeed(metric.speedKmh, settings.windSpeedUnit),
            metric.gustsKmh?.let { gusts ->
                stringResource(
                    R.string.metric_wind_gusts,
                    formatWindSpeed(gusts, settings.windSpeedUnit),
                )
            },
        )

        is WeatherMetricItem.Humidity -> Triple(
            stringResource(R.string.metric_humidity),
            stringResource(R.string.unit_percent_value, metric.percent),
            metric.dewPointC?.let { dew ->
                stringResource(
                    R.string.metric_dew_point,
                    formatTempOrDash(dew, settings.temperatureUnit),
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
            formatPressure(metric.hpa, settings.pressureUnit),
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
private fun formatTempOrDash(tempC: Double?, unit: TemperatureUnit): String {
    if (tempC == null) return "--"
    val converted = UnitConversions.convertTemperature(tempC, unit).roundToInt()
    return stringResource(R.string.temp_degree_value, converted)
}

@Composable
private fun formatWindSpeed(kmh: Double, unit: WindSpeedUnit): String {
    val converted = UnitConversions.convertWindSpeed(kmh, unit)
    return when (unit) {
        WindSpeedUnit.KMH -> stringResource(R.string.unit_kmh_value, converted.roundToInt())
        WindSpeedUnit.MS -> stringResource(R.string.unit_ms_value, converted)
        WindSpeedUnit.MPH -> stringResource(R.string.unit_mph_value, converted.roundToInt())
    }
}

@Composable
private fun formatPressure(hpa: Double, unit: PressureUnit): String {
    val converted = UnitConversions.convertPressure(hpa, unit).roundToInt()
    return when (unit) {
        PressureUnit.HPA -> stringResource(R.string.unit_hpa_value, converted)
        PressureUnit.MMHG -> stringResource(R.string.unit_mmhg_value, converted)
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
    onOpenPlaces: () -> Unit,
    onOpenSettings: () -> Unit,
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
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .semantics { contentDescription = loadingCd },
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = cityName,
                style = MaterialTheme.typography.headlineMedium,
                color = palette.onBackdropPrimary,
                modifier = Modifier.weight(1f),
            )
            TopActionButtons(
                palette = palette,
                onOpenPlaces = onOpenPlaces,
                onOpenSettings = onOpenSettings,
            )
        }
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
    onOpenPlaces: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = cityName,
                style = MaterialTheme.typography.headlineMedium,
                color = palette.onBackdropPrimary,
                modifier = Modifier.weight(1f),
            )
            TopActionButtons(
                palette = palette,
                onOpenPlaces = onOpenPlaces,
                onOpenSettings = onOpenSettings,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OfflineCloudIcon(tint = palette.onBackdropPrimary)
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
}

@Composable
private fun EmptyCityState(
    palette: AtmospherePalette,
    isLocating: Boolean,
    locationNotice: LocationErrorKind?,
    onSearchCity: () -> Unit,
    onOpenSettings: () -> Unit,
    onUseCurrentLocation: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            IconButton(onClick = onOpenSettings, modifier = Modifier.size(48.dp)) {
                val cd = stringResource(R.string.home_settings_cd)
                SettingsGearIcon(
                    tint = palette.onBackdropPrimary,
                    modifier = Modifier.semantics { contentDescription = cd },
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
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
                onClick = onSearchCity,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = if (LocalIsDarkTheme.current) Color(0xFF0A141E) else Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .heightIn(min = 48.dp),
            ) {
                Text(text = stringResource(R.string.action_search_city))
            }
            FilledTonalButton(
                onClick = onUseCurrentLocation,
                enabled = !isLocating,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = palette.cardSurface,
                    contentColor = palette.onCardPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .heightIn(min = 48.dp),
            ) {
                LocationPinIcon(tint = palette.accent)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isLocating) {
                        stringResource(R.string.location_locating)
                    } else {
                        stringResource(R.string.action_use_current_location)
                    },
                )
            }

            locationNotice?.let { err ->
                val msgRes = when (err) {
                    LocationErrorKind.PERMISSION_DENIED -> R.string.location_permission_denied
                    LocationErrorKind.LOCATION_DISABLED -> R.string.location_disabled
                    LocationErrorKind.UNAVAILABLE -> R.string.location_unavailable
                }
                Text(
                    text = stringResource(msgRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onBackdropSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun formatShortDayName(dateIso: String, locale: Locale): String = try {
    val name = LocalDate.parse(dateIso).dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
    name.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString() }
} catch (_: Exception) {
    dateIso
}
