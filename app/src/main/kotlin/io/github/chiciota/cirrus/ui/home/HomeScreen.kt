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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.model.AppSettings
import io.github.chiciota.cirrus.domain.model.MetricKind
import io.github.chiciota.cirrus.domain.model.WeatherAtmosphere
import io.github.chiciota.cirrus.ui.about.EntryRow
import io.github.chiciota.cirrus.ui.alerts.AlertBanner
import io.github.chiciota.cirrus.ui.alerts.AlertsUnavailableNote
import io.github.chiciota.cirrus.ui.alerts.rememberAlertFormatter
import io.github.chiciota.cirrus.ui.components.ChevronDownIcon
import io.github.chiciota.cirrus.ui.components.CirrusMotion
import io.github.chiciota.cirrus.ui.components.InlineAction
import io.github.chiciota.cirrus.ui.components.LocationButton
import io.github.chiciota.cirrus.ui.components.LocationPinIcon
import io.github.chiciota.cirrus.ui.components.OfflineCloudIcon
import io.github.chiciota.cirrus.ui.components.PressDepth
import io.github.chiciota.cirrus.ui.components.SettingsGearIcon
import io.github.chiciota.cirrus.ui.components.SoftButton
import io.github.chiciota.cirrus.ui.components.SoftIconButton
import io.github.chiciota.cirrus.ui.components.WeatherConditionIcon
import io.github.chiciota.cirrus.ui.components.fadingTopEdge
import io.github.chiciota.cirrus.ui.components.glidingItem
import io.github.chiciota.cirrus.ui.components.pressScale
import io.github.chiciota.cirrus.ui.components.rememberWeatherFormatter
import io.github.chiciota.cirrus.ui.components.scrolledPixels
import io.github.chiciota.cirrus.ui.places.LocationErrorKind
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalAtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalIsDarkTheme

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
    onOpenWidget: () -> Unit,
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
                                onOpenWidget = onOpenWidget,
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
    onOpenWidget: () -> Unit,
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
            start = ScreenMargin,
            top = 4.dp,
            end = ScreenMargin,
            bottom = 24.dp + navigationBar,
        ),
    ) {
        // 1. City header (+ pager dots + offline badge + optional non-blocking location notice)
        section(key = "city_header", spaceAbove = 0.dp) {
            CityHeaderSection(
                cityName = content.place.name,
                isCurrentLocation = content.place.isCurrentLocation,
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
            section(key = "alert_banner", spaceAbove = 12.dp) {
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
            section(key = "alerts_unavailable", spaceAbove = 12.dp) {
                AlertsUnavailableNote(content.alerts, alertFormatter, palette)
            }
        }

        // 3. Temperature, the day in one sentence, and what it feels like
        section(key = "hero", spaceAbove = 8.dp) {
            HeroSection(
                content = content,
                temperatureUnit = settings.temperatureUnit,
                formatter = formatter,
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

        // 4. Next 24 hours
        if (content.hourly.isNotEmpty()) {
            section(key = "hourly_24h") {
                HourlyForecastSection(
                    placeId = content.place.id,
                    items = content.hourly,
                    formatter = formatter,
                    palette = palette,
                    onOpenChart = { onOpenMetric(MetricKind.TEMPERATURE, false) },
                )
            }
        }

        // 5. Radar: only a door to it. Nothing is downloaded before the user opens it.
        section(key = "radar") {
            RadarEntryCard(
                placeId = content.place.id,
                nearbyBorders = content.nearbyBorders,
                palette = palette,
                onClick = onOpenRadar,
            )
        }

        // 6. Daily forecast
        if (content.daily.isNotEmpty()) {
            section(key = "daily_list") {
                DailyForecastSection(
                    placeId = content.place.id,
                    items = content.daily,
                    formatter = formatter,
                    palette = palette,
                    onOpenChart = { onOpenMetric(MetricKind.TEMPERATURE, true) },
                )
            }
        }

        // 7. Detail metric cards. One list item per row, so scrolling to them never has to build
        // all the cards within a single frame.
        if (content.metrics.isNotEmpty()) {
            section(key = "metric_title") {
                SectionTitle(text = stringResource(R.string.home_section_details), palette = palette)
            }
            val rows = arrangeMetrics(content.metrics, metricColumns)
            rows.forEachIndexed { index, row ->
                section(
                    key = "metric_row_${row.first().kind}",
                    spaceAbove = if (index == 0) 14.dp else 12.dp,
                ) {
                    MetricCardRow(
                        placeId = content.place.id,
                        metrics = row,
                        isWide = row.size < metricColumns,
                        formatter = formatter,
                        palette = palette,
                        onOpenMetric = { kind -> onOpenMetric(kind, false) },
                    )
                }
            }
        }

        section(key = "widget_entry") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = palette.cardSurface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                EntryRow(
                    title = stringResource(R.string.home_widget_title),
                    text = stringResource(R.string.home_widget_subtitle),
                    palette = palette,
                    onClick = onOpenWidget,
                )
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
    spaceAbove: Dp = 32.dp,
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

/**
 * The name of the city is the way to all the cities. [onRefresh] is offered to TalkBack users, who
 * cannot pull to refresh.
 */
@Composable
private fun CityTopBar(
    cityName: String,
    palette: AtmospherePalette,
    onOpenPlaces: () -> Unit,
    onOpenSettings: () -> Unit,
    isCurrentLocation: Boolean = false,
    onRefresh: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val refreshLabel = stringResource(R.string.home_refresh_cd)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                // The ripple is wider than the text, and the text still starts at the margin.
                .offset(x = -CityButtonPadding)
                .pressScale(interactionSource, PressDepth.BUTTON)
                .clip(RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClickLabel = stringResource(R.string.home_places_cd),
                    role = Role.Button,
                    onClick = onOpenPlaces,
                )
                .heightIn(min = 48.dp)
                .padding(horizontal = CityButtonPadding, vertical = 6.dp)
                .semantics(mergeDescendants = true) {
                    heading()
                    if (onRefresh != null) {
                        customActions = listOf(
                            CustomAccessibilityAction(refreshLabel) {
                                onRefresh()
                                true
                            },
                        )
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isCurrentLocation) LocationPinIcon(tint = palette.onBackdropPrimary, size = 20.dp)
            Text(
                text = cityName,
                style = MaterialTheme.typography.titleLarge,
                color = palette.onBackdropPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            ChevronDownIcon(tint = palette.onBackdropSecondary)
        }
        SettingsButton(palette, onOpenSettings)
    }
}

@Composable
private fun SettingsButton(palette: AtmospherePalette, onClick: () -> Unit) {
    val label = stringResource(R.string.home_settings_cd)
    SoftIconButton(onClick = onClick, modifier = Modifier.offset(x = 12.dp)) {
        SettingsGearIcon(
            tint = palette.onBackdropPrimary,
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

@Composable
private fun CityHeaderSection(
    cityName: String,
    isCurrentLocation: Boolean,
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
    Column {
        CityTopBar(
            cityName = cityName,
            palette = palette,
            onOpenPlaces = onOpenPlaces,
            onOpenSettings = onOpenSettings,
            isCurrentLocation = isCurrentLocation,
            onRefresh = onRefresh,
        )

        if (pageCount > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(pageCount) { index ->
                    val selected = index == currentPageIndex
                    Box(
                        modifier = Modifier
                            .size(width = if (selected) 14.dp else 5.dp, height = 5.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) {
                                    palette.onBackdropPrimary
                                } else {
                                    palette.onBackdropSecondary.copy(alpha = 0.45f)
                                },
                            ),
                    )
                }
            }
        }

        if (isOffline) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.cardSurface,
                modifier = Modifier
                    .padding(top = 12.dp)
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
        shape = RoundedCornerShape(20.dp),
        color = palette.cardSurface,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) {
        Column(
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(msgRes),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onCardSecondary,
            )
            InlineAction(stringResource(R.string.action_search_city), palette.onCardPrimary, onSearchManual)
        }
    }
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
                ).forEach { (label, onClick) -> InlineAction(label, palette.onCardPrimary, onClick) }
            }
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
            .padding(start = ScreenMargin, end = ScreenMargin, top = 4.dp, bottom = 12.dp)
            .semantics { contentDescription = loadingCd },
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        CityTopBar(cityName, palette, onOpenPlaces, onOpenSettings)
        // The same shapes as the loaded screen, so the weather appears where the eye already is.
        listOf(
            Modifier.width(210.dp).height(112.dp),
            Modifier.fillMaxWidth(0.8f).height(28.dp),
            Modifier.fillMaxWidth().height(150.dp),
            Modifier.fillMaxWidth().height(124.dp),
        ).forEach { shape ->
            SkeletonBlock(color = palette.cardSurface, alpha = pulseAlpha, modifier = shape)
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
            .padding(start = ScreenMargin, end = ScreenMargin, top = 4.dp, bottom = 12.dp),
    ) {
        CityTopBar(cityName, palette, onOpenPlaces, onOpenSettings)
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
            SoftButton(onClick = onRetry, isPrimary = true, palette = palette) {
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
            .padding(start = ScreenMargin, end = ScreenMargin, top = 4.dp, bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            SettingsButton(palette, onOpenSettings)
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
                inks = palette.weather,
                size = 96.dp,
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
            SoftButton(
                onClick = onSearchCity,
                isPrimary = true,
                palette = palette,
                modifier = Modifier.fillMaxWidth(0.82f),
            ) {
                Text(text = stringResource(R.string.action_search_city))
            }
            LocationButton(
                isLocating = isLocating,
                palette = palette,
                onClick = onUseCurrentLocation,
                modifier = Modifier.fillMaxWidth(0.82f),
            )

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

private val CityButtonPadding = 8.dp
