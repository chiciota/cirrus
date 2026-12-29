package io.github.chiciota.cirrus.ui.home

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.model.AppSettings
import io.github.chiciota.cirrus.domain.model.MetricKind
import io.github.chiciota.cirrus.domain.model.TemperatureUnit
import io.github.chiciota.cirrus.domain.model.WeatherAtmosphere
import io.github.chiciota.cirrus.domain.model.WeatherSummary
import io.github.chiciota.cirrus.ui.alerts.AlertBanner
import io.github.chiciota.cirrus.ui.alerts.AlertsUnavailableNote
import io.github.chiciota.cirrus.ui.alerts.rememberAlertFormatter
import io.github.chiciota.cirrus.ui.components.ChevronRightIcon
import io.github.chiciota.cirrus.ui.components.CirrusMotion
import io.github.chiciota.cirrus.ui.components.LocationPinIcon
import io.github.chiciota.cirrus.ui.components.OfflineCloudIcon
import io.github.chiciota.cirrus.ui.components.PlacesListIcon
import io.github.chiciota.cirrus.ui.components.RadarIcon
import io.github.chiciota.cirrus.ui.components.SettingsGearIcon
import io.github.chiciota.cirrus.ui.components.SummaryFormatter
import io.github.chiciota.cirrus.ui.components.TemperatureRangeBar
import io.github.chiciota.cirrus.ui.components.WeatherConditionIcon
import io.github.chiciota.cirrus.ui.components.WeatherFormatter
import io.github.chiciota.cirrus.ui.components.WmoWeatherResources
import io.github.chiciota.cirrus.ui.components.fadingTopEdge
import io.github.chiciota.cirrus.ui.components.glidingItem
import io.github.chiciota.cirrus.ui.components.pressScale
import io.github.chiciota.cirrus.ui.components.rememberWeatherFormatter
import io.github.chiciota.cirrus.ui.components.scrolledPixels
import io.github.chiciota.cirrus.ui.components.sharedPanel
import io.github.chiciota.cirrus.ui.places.LocationErrorKind
import io.github.chiciota.cirrus.ui.radar.RadarPanelShape
import io.github.chiciota.cirrus.ui.radar.radarPanelKey
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalAtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalIsDarkTheme
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    screenState: HomeScreenState,
    newVersion: String?,
    onOpenReleasePage: () -> Unit,
    onDismissNewVersion: () -> Unit,
    onRefreshPlace: (Long) -> Unit,
    onOpenPlaces: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestCurrentLocation: (fallbackName: String) -> Unit,
    onLocationPermissionDenied: () -> Unit,
    onDismissLocationNotice: () -> Unit,
    onConsumeSelectedPlace: () -> Unit,
    onVisibleAtmosphereChanged: (WeatherAtmosphere?) -> Unit,
    onOpenMetric: (placeId: Long, kind: MetricKind, startsWithDays: Boolean) -> Unit,
    onOpenAlerts: (placeId: Long) -> Unit,
    onOpenRadar: (placeId: Long) -> Unit,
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

    if (!screenState.isLoaded) return

    if (screenState.pages.isEmpty()) {
        LaunchedEffect(Unit) { onVisibleAtmosphereChanged(null) }
        Box(modifier = modifier.fillMaxSize()) {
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

    Box(modifier = modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            key = { index -> screenState.pages[index].place.id },
            modifier = Modifier.fillMaxSize(),
        ) { pageIndex ->
            AnimatedContent(
                targetState = screenState.pages[pageIndex],
                contentKey = { it::class },
                transitionSpec = CirrusMotion.contentSwap(),
                label = "pageState",
            ) { page ->
                when (page) {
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

                    is PlaceWeatherPage.Ready -> {
                        // The actions hold on to the id alone, so they survive a weather refresh.
                        val placeId = page.place.id
                        val onRefresh = { onRefreshPlace(placeId) }
                        PullToRefreshBox(
                            isRefreshing = page.isRefreshing,
                            onRefresh = onRefresh,
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding(),
                        ) {
                            WeatherContentState(
                                content = page.content,
                                settings = screenState.settings,
                                pageCount = screenState.pages.size,
                                currentPageIndex = pageIndex,
                                locationNotice = screenState.locationNotice,
                                newVersion = newVersion,
                                palette = palette,
                                darkTheme = darkTheme,
                                onOpenReleasePage = onOpenReleasePage,
                                onDismissNewVersion = onDismissNewVersion,
                                onRefresh = onRefresh,
                                onOpenPlaces = onOpenPlaces,
                                onOpenSettings = onOpenSettings,
                                onDismissLocationNotice = onDismissLocationNotice,
                                onOpenMetric = { kind, startsWithDays ->
                                    onOpenMetric(placeId, kind, startsWithDays)
                                },
                                onOpenAlerts = { onOpenAlerts(placeId) },
                                onOpenRadar = { onOpenRadar(placeId) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WeatherContentState(
    content: HomeUiState.Content,
    settings: AppSettings,
    pageCount: Int,
    currentPageIndex: Int,
    locationNotice: LocationErrorKind?,
    newVersion: String?,
    palette: AtmospherePalette,
    darkTheme: Boolean,
    onOpenReleasePage: () -> Unit,
    onDismissNewVersion: () -> Unit,
    onRefresh: () -> Unit,
    onOpenPlaces: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissLocationNotice: () -> Unit,
    onOpenMetric: (kind: MetricKind, startsWithDays: Boolean) -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenRadar: () -> Unit,
) {
    val formatter = rememberWeatherFormatter(settings)
    val alertFormatter = rememberAlertFormatter(content.zone, content.alerts.evaluatedAtEpochSeconds)
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val metricColumns = metricColumnCount()

    // Cards stay built one screen around the visible part, so a scroll moves them instead of
    // building them again.
    val listState = rememberLazyListState(
        cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 1f, behindFraction = 1f) },
    )
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().fadingTopEdge { listState.scrolledPixels() },
        contentPadding = PaddingValues(
            start = 20.dp,
            top = 12.dp,
            end = 20.dp,
            bottom = 24.dp + navigationBar,
        ),
    ) {
        // 1. City header (+ pager dots + offline badge + optional non-blocking location notice)
        section(key = "city_header", spaceAbove = 0.dp) {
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

        // 2. Official warnings: shown only when there is one, or when the source is silent
        if (content.alerts.items.isNotEmpty()) {
            section(key = "alert_banner") {
                AlertBanner(
                    placeId = content.place.id,
                    alerts = content.alerts,
                    formatter = alertFormatter,
                    darkTheme = darkTheme,
                    onClick = onOpenAlerts,
                )
            }
        }
        if (content.alerts.isUnavailable) {
            section(key = "alerts_unavailable") {
                AlertsUnavailableNote(content.alerts, alertFormatter, palette)
            }
        }

        // 3. Hero temperature block
        section(key = "hero_temp") {
            HeroTemperatureSection(
                currentTempC = content.currentTemperatureC,
                apparentTempC = content.apparentTemperatureC,
                todayHighC = content.todayHighC,
                todayLowC = content.todayLowC,
                weatherCode = content.currentWeatherCode,
                isDay = content.isDay,
                formatter = formatter,
                palette = palette,
            )
        }

        // 4. Morning one-line summary
        section(key = "one_line_summary") {
            SummaryHighlightCard(
                summary = content.summary,
                temperatureUnit = settings.temperatureUnit,
                palette = palette,
            )
        }

        if (newVersion != null) {
            section(key = "new_version") {
                NewVersionCard(
                    version = newVersion,
                    palette = palette,
                    onOpen = onOpenReleasePage,
                    onDismiss = onDismissNewVersion,
                )
            }
        }

        // 5. Next 24 hours
        if (content.hourly.isNotEmpty()) {
            section(key = "hourly_24h") {
                HourlyForecastSection(
                    items = content.hourly,
                    formatter = formatter,
                    palette = palette,
                    onOpenChart = { onOpenMetric(MetricKind.TEMPERATURE, false) },
                )
            }
        }

        // 6. Radar: only a door to it. Nothing is downloaded before the user opens it.
        section(key = "radar") {
            RadarEntryCard(
                placeId = content.place.id,
                palette = palette,
                onClick = onOpenRadar,
            )
        }

        // 7. Daily forecast
        if (content.daily.isNotEmpty()) {
            section(key = "daily_list") {
                DailyForecastSection(
                    items = content.daily,
                    formatter = formatter,
                    palette = palette,
                    onOpenChart = { onOpenMetric(MetricKind.TEMPERATURE, true) },
                )
            }
        }

        // 8. Detail metric cards. One list item per row, so scrolling to them never has to build
        // all the cards within a single frame.
        if (content.metrics.isNotEmpty()) {
            section(key = "metric_title") {
                SectionTitle(text = stringResource(R.string.home_section_details), palette = palette)
            }
            val rows = content.metrics.chunked(metricColumns)
            rows.forEachIndexed { index, row ->
                section(
                    key = "metric_row_${row.first().kind}",
                    spaceAbove = if (index == 0) 10.dp else 12.dp,
                ) {
                    MetricCardRow(
                        placeId = content.place.id,
                        metrics = row,
                        formatter = formatter,
                        palette = palette,
                        onOpenMetric = { kind -> onOpenMetric(kind, false) },
                    )
                }
            }
        }

        section(key = "source_footer") {
            SourceFooter(updatedTimeLabel = content.updatedTimeLabel, palette = palette)
        }
    }
}

/** A list section that glides to its new place when a warning appears or disappears above it. */
private fun LazyListScope.section(
    key: String,
    spaceAbove: Dp = 24.dp,
    content: @Composable () -> Unit,
) {
    item(key = key, contentType = key.substringBefore("_row_")) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(glidingItem())
                .padding(top = spaceAbove),
        ) {
            content()
        }
    }
}

@Composable
private fun TopActionButtons(
    palette: AtmospherePalette,
    onOpenPlaces: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onOpenPlaces, modifier = Modifier.size(48.dp)) {
            val cd = stringResource(R.string.home_places_cd)
            PlacesListIcon(
                tint = palette.onBackdropPrimary,
                modifier = Modifier.semantics { contentDescription = cd },
            )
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
            val refreshLabel = stringResource(R.string.home_refresh_cd)
            Column(
                // TalkBack users cannot pull to refresh, so the header offers it as an action.
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {
                        heading()
                        customActions = listOf(
                            CustomAccessibilityAction(refreshLabel) {
                                onRefresh()
                                true
                            },
                        )
                    },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroTemperatureSection(
    currentTempC: Double?,
    apparentTempC: Double?,
    todayHighC: Double?,
    todayLowC: Double?,
    weatherCode: Int?,
    isDay: Boolean,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
) {
    val fontScale = LocalDensity.current.fontScale
    val heroText = formatter.temperature(currentTempC)
    val feelsLike = apparentTempC?.let { stringResource(R.string.home_feels_like, formatter.temperature(it)) }
    val high = todayHighC?.let { stringResource(R.string.home_high_short, formatter.temperature(it)) }
    val low = todayLowC?.let { stringResource(R.string.home_low_short, formatter.temperature(it)) }
    val spoken = listOfNotNull(heroText, feelsLike, high, low).joinToString()

    Column(
        modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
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
            listOfNotNull(feelsLike, high, low).forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onBackdropSecondary,
                )
            }
        }
    }
}

@Composable
private fun SummaryHighlightCard(
    summary: WeatherSummary,
    temperatureUnit: TemperatureUnit,
    palette: AtmospherePalette,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ENGLISH
    val summaryText = remember(summary, temperatureUnit, locale, context) {
        SummaryFormatter.format(
            context = context,
            summary = summary,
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

/** Section heading that also opens the matching chart. */
@Composable
private fun ChartSectionHeader(
    title: String,
    palette: AtmospherePalette,
    onOpenChart: () -> Unit,
) {
    val label = stringResource(R.string.home_temperature_chart_cd, title)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onOpenChart)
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
        ChevronRightIcon(tint = palette.onBackdropSecondary)
    }
}

@Composable
internal fun SectionTitle(text: String, palette: AtmospherePalette) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = palette.onBackdropSecondary,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun HourlyForecastSection(
    items: List<HourlyForecastItem>,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
    onOpenChart: () -> Unit,
) {
    val showsChance = items.any { it.precipitationProbabilityPercent.isWorthShowing() }
    val interactionSource = remember { MutableInteractionSource() }

    Column {
        ChartSectionHeader(stringResource(R.string.home_section_hourly), palette, onOpenChart)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.cardSurface,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .pressScale(interactionSource)
                .openOnTap(interactionSource, onOpenChart),
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(items = items, key = { it.epochSeconds }) { item ->
                    HourlyColumnItem(
                        item = item,
                        showsChance = showsChance,
                        formatter = formatter,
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
    showsChance: Boolean,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
) {
    val timeLabel = if (item.isNow) {
        stringResource(R.string.home_now)
    } else {
        formatter.hour(item.hourOfDay)
    }
    val tempLabel = formatter.temperature(item.temperatureC)
    val chance = item.precipitationProbabilityPercent.takeIf { it.isWorthShowing() }
    val spoken = listOfNotNull(
        stringResource(
            R.string.hourly_item_cd,
            timeLabel,
            stringResource(WmoWeatherResources.descriptionRes(item.weatherCode)),
            tempLabel,
        ),
        chance?.let { stringResource(R.string.precipitation_chance_cd, it) },
    ).joinToString()

    Column(
        modifier = Modifier
            .widthIn(min = 56.dp)
            .padding(horizontal = 6.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
            size = 26.dp,
        )
        Text(
            text = tempLabel,
            style = MaterialTheme.typography.titleMedium,
            color = palette.onCardPrimary,
            maxLines = 1,
            softWrap = false,
        )
        // The line exists for every hour or for none, so columns stay aligned without a gap.
        if (showsChance) {
            Text(
                text = chance?.let(formatter::percent).orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = palette.accent,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** Below this, a chance of rain is noise and would only clutter the list. */
private const val MIN_SHOWN_CHANCE_PERCENT = 20

private fun Int?.isWorthShowing(): Boolean = this != null && this >= MIN_SHOWN_CHANCE_PERCENT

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

/** Weather comes first, so this waits below it and goes away for good when dismissed. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewVersionCard(
    version: String,
    palette: AtmospherePalette,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 6.dp)) {
            Text(
                text = stringResource(R.string.update_available, version),
                style = MaterialTheme.typography.titleSmall,
                color = palette.onCardPrimary,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                listOf(
                    stringResource(R.string.update_open) to onOpen,
                    stringResource(R.string.update_dismiss) to onDismiss,
                ).forEach { (label, onClick) ->
                    TextButton(
                        onClick = onClick,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelLarge, color = palette.accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun RadarEntryCard(
    placeId: Long,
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
        border = BorderStroke(1.dp, palette.cardBorder),
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interactionSource)
            .sharedPanel(radarPanelKey(placeId), RadarPanelShape)
            .semantics { role = Role.Button },
    ) {
        Row(
            modifier = Modifier
                .clearAndSetSemantics { contentDescription = "$title, $note" }
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            RadarIcon(tint = palette.accent)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.onCardPrimary,
                )
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onCardSecondary,
                )
            }
            ChevronRightIcon(tint = palette.onCardSecondary)
        }
    }
}

@Composable
private fun DailyForecastSection(
    items: List<DailyForecastItem>,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
    onOpenChart: () -> Unit,
) {
    val showsChance = items.any { it.precipitationProbabilityMaxPercent.isWorthShowing() }
    val interactionSource = remember { MutableInteractionSource() }
    val fontScale = LocalDensity.current.fontScale

    Column {
        ChartSectionHeader(stringResource(R.string.home_section_daily), palette, onOpenChart)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.cardSurface,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .pressScale(interactionSource)
                .openOnTap(interactionSource, onOpenChart),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stacked = fontScale >= 1.45f || maxWidth < 310.dp
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    items.forEachIndexed { index, item ->
                        DailyRowItem(
                            item = item,
                            showsChance = showsChance,
                            formatter = formatter,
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
    showsChance: Boolean,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
    stacked: Boolean,
) {
    val dayLabel = if (item.isToday) {
        stringResource(R.string.home_today)
    } else {
        formatter.shortDay(item.dateIso)
    }
    val minLabel = formatter.temperature(item.minTempC)
    val maxLabel = formatter.temperature(item.maxTempC)
    val chance = item.precipitationProbabilityMaxPercent.takeIf { it.isWorthShowing() }
    val spoken = listOfNotNull(
        stringResource(
            R.string.daily_item_cd,
            dayLabel,
            stringResource(WmoWeatherResources.descriptionRes(item.weatherCode)),
            minLabel,
            maxLabel,
        ),
        chance?.let { stringResource(R.string.precipitation_chance_cd, it) },
    ).joinToString()

    if (stacked) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics { contentDescription = spoken }
                .padding(vertical = 13.dp),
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
                    if (chance != null) {
                        Text(
                            text = formatter.percent(chance),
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
                .clearAndSetSemantics { contentDescription = spoken }
                .padding(vertical = 13.dp),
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
            if (showsChance) {
                Text(
                    text = chance?.let(formatter::percent).orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.width(36.dp),
                )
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

/** Open-Meteo data is licensed CC BY 4.0 and has to be credited where it is shown. */
@Composable
private fun SourceFooter(updatedTimeLabel: String, palette: AtmospherePalette) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = stringResource(R.string.home_footer_updated, updatedTimeLabel),
            style = MaterialTheme.typography.bodySmall,
            color = palette.onBackdropSecondary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.home_footer_source),
            style = MaterialTheme.typography.bodySmall,
            color = palette.onBackdropSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LoadingWeatherState(
    cityName: String,
    palette: AtmospherePalette,
    onOpenPlaces: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "loadingPulse")
    val pulse = transition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeletonAlpha",
    )
    val pulseAlpha = { pulse.value }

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
    alpha: () -> Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .graphicsLayer { this.alpha = alpha() }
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
                    contentColor = palette.onAccent,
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
                    contentColor = palette.onAccent,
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
