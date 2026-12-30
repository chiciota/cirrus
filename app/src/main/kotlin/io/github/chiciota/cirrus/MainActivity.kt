package io.github.chiciota.cirrus

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dagger.hilt.android.AndroidEntryPoint
import io.github.chiciota.cirrus.background.LaunchTarget
import io.github.chiciota.cirrus.data.local.AppLocaleManager
import io.github.chiciota.cirrus.data.repository.UpdateRepository
import io.github.chiciota.cirrus.domain.model.ThemePreference
import io.github.chiciota.cirrus.domain.model.TimeOfDayBucket
import io.github.chiciota.cirrus.domain.model.WeatherAtmosphere
import io.github.chiciota.cirrus.domain.model.WeatherVisualGroup
import io.github.chiciota.cirrus.ui.about.AboutScreen
import io.github.chiciota.cirrus.ui.about.LicensesScreen
import io.github.chiciota.cirrus.ui.alerts.AlertsScreen
import io.github.chiciota.cirrus.ui.components.AtmosphericBackdrop
import io.github.chiciota.cirrus.ui.components.CirrusMotion
import io.github.chiciota.cirrus.ui.components.LocalSharedTransitionScope
import io.github.chiciota.cirrus.ui.details.MetricDetailScreen
import io.github.chiciota.cirrus.ui.details.MetricDetailViewModel
import io.github.chiciota.cirrus.ui.home.HomeScreen
import io.github.chiciota.cirrus.ui.home.HomeViewModel
import io.github.chiciota.cirrus.ui.home.PlaceWeatherPage
import io.github.chiciota.cirrus.ui.navigation.CirrusDestination
import io.github.chiciota.cirrus.ui.places.PlacesScreen
import io.github.chiciota.cirrus.ui.places.PlacesViewModel
import io.github.chiciota.cirrus.ui.radar.RadarScreen
import io.github.chiciota.cirrus.ui.radar.RadarViewModel
import io.github.chiciota.cirrus.ui.settings.SettingsScreen
import io.github.chiciota.cirrus.ui.settings.SettingsViewModel
import io.github.chiciota.cirrus.ui.settings.WidgetScreen
import io.github.chiciota.cirrus.ui.theme.CirrusTheme
import io.github.chiciota.cirrus.ui.theme.LocalAtmospherePalette
import io.github.chiciota.cirrus.ui.update.UpdateViewModel
import java.time.ZoneId

/** Shown until the first weather is known. Its greys are a small step away from every other sky. */
private val QuietSky = WeatherAtmosphere(WeatherVisualGroup.CLOUDY, TimeOfDayBucket.NIGHT)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** Set by a widget or a notification, cleared once the screen has followed it. */
    private var launchTarget by mutableStateOf<LaunchTarget?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapBaseContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        // A restored activity still carries the old intent, which was already followed.
        if (savedInstanceState == null) launchTarget = LaunchTarget.from(intent)
        setContent {
            CirrusApp(
                activity = this,
                launchTarget = launchTarget,
                onLaunchTargetFollowed = { launchTarget = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        LaunchTarget.from(intent)?.let { launchTarget = it }
    }
}

@Composable
private fun CirrusApp(
    activity: ComponentActivity,
    launchTarget: LaunchTarget?,
    onLaunchTargetFollowed: () -> Unit,
) {
    val homeViewModel: HomeViewModel = viewModel(
        viewModelStoreOwner = activity,
        factory = activity.defaultViewModelProviderFactory,
    )
    val homeState by homeViewModel.screenState.collectAsStateWithLifecycle()
    val updateViewModel: UpdateViewModel = viewModel(
        viewModelStoreOwner = activity,
        factory = activity.defaultViewModelProviderFactory,
    )
    val availableUpdate by updateViewModel.availableUpdate.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    // The new version is only announced. Downloading and installing stay with the browser.
    val openReleasePage: () -> Unit = {
        runCatching { uriHandler.openUri(UpdateRepository.RELEASE_PAGE) }
    }
    LifecycleStartEffect(homeViewModel) {
        homeViewModel.onAppForeground()
        updateViewModel.onAppForeground()
        onStopOrDispose { }
    }
    // Lets Android time, and prepare for, the moment real content is on the screen.
    ReportDrawnWhen { homeState.isLoaded }

    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (homeState.settings.theme) {
        ThemePreference.SYSTEM -> systemDark
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    LaunchedEffect(darkTheme) {
        val barStyle = if (darkTheme) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        activity.enableEdgeToEdge(
            statusBarStyle = barStyle,
            navigationBarStyle = barStyle,
        )
    }

    var activeAtmosphere by remember { mutableStateOf<WeatherAtmosphere?>(null) }
    val backStack = rememberNavBackStack(CirrusDestination.Home)

    LaunchedEffect(launchTarget) {
        if (launchTarget == null) return@LaunchedEffect
        while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        homeViewModel.openPlace(launchTarget.placeId, launchTarget.updatesLocation)
        if (launchTarget.opensAlerts) backStack.add(CirrusDestination.Alerts(launchTarget.placeId))
        onLaunchTargetFollowed()
    }

    // After a recreation on an inner screen, home has not reported its visible page yet.
    val fallbackAtmosphere = homeState.pages
        .firstNotNullOfOrNull { (it as? PlaceWeatherPage.Ready)?.content?.atmosphere }
        ?: QuietSky

    CirrusTheme(
        darkTheme = darkTheme,
        atmosphere = activeAtmosphere ?: fallbackAtmosphere,
    ) {
        AtmosphericBackdrop(palette = LocalAtmospherePalette.current) {
            SharedTransitionLayout {
                CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                    NavDisplay(
                        backStack = backStack,
                        transitionSpec = { CirrusMotion.pageTransition(isBack = false) },
                        popTransitionSpec = { CirrusMotion.pageTransition(isBack = true) },
                        predictivePopTransitionSpec = { CirrusMotion.draggedPageTransition() },
                        onBack = {
                            if (backStack.size > 1) {
                                backStack.removeLastOrNull()
                            }
                        },
                        entryDecorators = listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator(),
                        ),
                        entryProvider = entryProvider {
                            entry<CirrusDestination.Home> {
                                HomeScreen(
                                    screenState = homeState,
                                    newVersion = availableUpdate?.takeUnless { it.isDismissed }?.version,
                                    onOpenReleasePage = openReleasePage,
                                    onDismissNewVersion = updateViewModel::dismiss,
                                    onRefreshPlace = { placeId ->
                                        homeViewModel.refreshPlace(placeId = placeId, force = true)
                                    },
                                    onOpenPlaces = {
                                        if (backStack.lastOrNull() != CirrusDestination.Places) {
                                            backStack.add(CirrusDestination.Places)
                                        }
                                    },
                                    onOpenSettings = {
                                        if (backStack.lastOrNull() != CirrusDestination.Settings) {
                                            backStack.add(CirrusDestination.Settings)
                                        }
                                    },
                                    onRequestCurrentLocation = { fallbackName ->
                                        homeViewModel.requestCurrentLocation(fallbackName)
                                    },
                                    onLocationPermissionDenied = {
                                        homeViewModel.reportLocationPermissionDenied()
                                    },
                                    onDismissLocationNotice = {
                                        homeViewModel.dismissLocationNotice()
                                    },
                                    onConsumeSelectedPlace = {
                                        homeViewModel.consumeSelectedPlace()
                                    },
                                    onVisibleAtmosphereChanged = { atmosphere ->
                                        activeAtmosphere = atmosphere
                                    },
                                    onOpenMetric = { placeId, kind, startsWithDays ->
                                        if (backStack.lastOrNull() == CirrusDestination.Home) {
                                            backStack.add(
                                                CirrusDestination.MetricDetail(placeId, kind, startsWithDays),
                                            )
                                        }
                                    },
                                    onOpenAlerts = { placeId ->
                                        if (backStack.lastOrNull() == CirrusDestination.Home) {
                                            backStack.add(CirrusDestination.Alerts(placeId))
                                        }
                                    },
                                    onOpenRadar = { placeId ->
                                        if (backStack.lastOrNull() == CirrusDestination.Home) {
                                            backStack.add(CirrusDestination.Radar(placeId))
                                        }
                                    },
                                    onOpenWidget = {
                                        if (backStack.lastOrNull() == CirrusDestination.Home) {
                                            backStack.add(CirrusDestination.Widget)
                                        }
                                    },
                                )
                            }

                            entry<CirrusDestination.Alerts>(metadata = OpensFromCard) { destination ->
                                AlertsScreen(
                                    placeId = destination.placeId,
                                    content = homeState.pages
                                        .firstOrNull { it.place.id == destination.placeId }
                                        .let { it as? PlaceWeatherPage.Ready }
                                        ?.content,
                                    onBack = {
                                        if (backStack.size > 1) backStack.removeLastOrNull()
                                    },
                                )
                            }

                            entry<CirrusDestination.Radar>(metadata = OpensFromCard) { destination ->
                                val radarViewModel: RadarViewModel = viewModel(
                                    factory = activity.defaultViewModelProviderFactory,
                                )
                                val radarState by radarViewModel.uiState.collectAsStateWithLifecycle()
                                LifecycleStartEffect(radarViewModel) {
                                    radarViewModel.onScreenStarted()
                                    onStopOrDispose { radarViewModel.onScreenStopped() }
                                }
                                val page = homeState.pages
                                    .firstOrNull { it.place.id == destination.placeId }

                                RadarScreen(
                                    place = page?.place,
                                    zone = (page as? PlaceWeatherPage.Ready)?.content?.zone
                                        ?: ZoneId.systemDefault(),
                                    language = homeState.settings.language,
                                    state = radarState,
                                    isMapSupported = radarViewModel.isMapSupported,
                                    onBack = {
                                        if (backStack.size > 1) backStack.removeLastOrNull()
                                    },
                                    onAreaVisible = radarViewModel::onAreaVisible,
                                    onSelectFrame = radarViewModel::select,
                                    onTogglePlayback = radarViewModel::togglePlayback,
                                    onRetry = radarViewModel::retry,
                                )
                            }

                            entry<CirrusDestination.MetricDetail>(metadata = OpensFromCard) { destination ->
                                val detailViewModel: MetricDetailViewModel = viewModel(
                                    factory = activity.defaultViewModelProviderFactory,
                                )
                                LaunchedEffect(destination) {
                                    detailViewModel.show(destination.placeId, destination.kind)
                                }
                                val detailState by detailViewModel.uiState.collectAsStateWithLifecycle()

                                MetricDetailScreen(
                                    placeId = destination.placeId,
                                    kind = destination.kind,
                                    startsWithDays = destination.startsWithDays,
                                    content = homeState.pages
                                        .firstOrNull { it.place.id == destination.placeId }
                                        .let { it as? PlaceWeatherPage.Ready }
                                        ?.content,
                                    state = detailState,
                                    settings = homeState.settings,
                                    onBack = {
                                        if (backStack.size > 1) backStack.removeLastOrNull()
                                    },
                                )
                            }

                            entry<CirrusDestination.Places> {
                                val placesViewModel: PlacesViewModel = viewModel(
                                    factory = activity.defaultViewModelProviderFactory,
                                )
                                val placesState by placesViewModel.uiState.collectAsStateWithLifecycle()
                                val removedPlace by placesViewModel.removedPlace.collectAsStateWithLifecycle()

                                PlacesScreen(
                                    uiState = placesState,
                                    onBack = {
                                        if (backStack.size > 1) backStack.removeLastOrNull()
                                    },
                                    onQueryChanged = placesViewModel::onQueryChanged,
                                    onSelectSearchResult = { result ->
                                        placesViewModel.selectSearchResult(result) { placeId ->
                                            homeViewModel.selectPlace(placeId)
                                            if (backStack.size > 1) backStack.removeLastOrNull()
                                        }
                                    },
                                    onSelectSavedPlace = { placeId ->
                                        homeViewModel.selectPlace(placeId)
                                        if (backStack.size > 1) backStack.removeLastOrNull()
                                    },
                                    onMoveUp = placesViewModel::movePlaceUp,
                                    onMoveDown = placesViewModel::movePlaceDown,
                                    removedPlace = removedPlace,
                                    onDeletePlace = placesViewModel::deletePlace,
                                    onUndoDelete = placesViewModel::undoDelete,
                                    onRemovalSettled = placesViewModel::forgetRemovedPlace,
                                    onRequestCurrentLocation = { fallbackName ->
                                        placesViewModel.resolveAndAddCurrentLocation(fallbackName) { placeId ->
                                            homeViewModel.selectPlace(placeId)
                                            if (backStack.size > 1) backStack.removeLastOrNull()
                                        }
                                    },
                                    onPermissionDenied = placesViewModel::reportPermissionDenied,
                                )
                            }

                            entry<CirrusDestination.About> {
                                AboutScreen(
                                    onBack = {
                                        if (backStack.size > 1) backStack.removeLastOrNull()
                                    },
                                    onOpenLicenses = {
                                        if (backStack.lastOrNull() == CirrusDestination.About) {
                                            backStack.add(CirrusDestination.Licenses)
                                        }
                                    },
                                )
                            }

                            entry<CirrusDestination.Licenses> {
                                LicensesScreen(
                                    onBack = {
                                        if (backStack.size > 1) backStack.removeLastOrNull()
                                    },
                                )
                            }

                            entry<CirrusDestination.Settings> {
                                val settingsViewModel: SettingsViewModel = viewModel(
                                    factory = activity.defaultViewModelProviderFactory,
                                )
                                val readSettings by settingsViewModel.settings.collectAsStateWithLifecycle()
                                val readPlaces by settingsViewModel.places.collectAsStateWithLifecycle()
                                // Home already knows both, so the first frame is the right one.
                                val settings = readSettings ?: homeState.settings
                                val places = readPlaces ?: homeState.pages.map { it.place }
                                val isKnown = homeState.isLoaded || (readSettings != null && readPlaces != null)
                                if (!isKnown) return@entry

                                SettingsScreen(
                                    settings = settings,
                                    places = places,
                                    onBack = {
                                        if (backStack.size > 1) backStack.removeLastOrNull()
                                    },
                                    onSelectLanguage = { lang, onSaved ->
                                        settingsViewModel.setLanguage(lang, onSaved)
                                    },
                                    onSelectTheme = settingsViewModel::setTheme,
                                    onSelectTemperatureUnit = settingsViewModel::setTemperatureUnit,
                                    onSelectWindSpeedUnit = settingsViewModel::setWindSpeedUnit,
                                    onSelectPressureUnit = settingsViewModel::setPressureUnit,
                                    onSelectWeatherModel = settingsViewModel::setWeatherModel,
                                    onChangeBackground = settingsViewModel::updateBackground,
                                    onOpenWidget = {
                                        if (backStack.lastOrNull() == CirrusDestination.Settings) {
                                            backStack.add(CirrusDestination.Widget)
                                        }
                                    },
                                    newVersion = availableUpdate?.version,
                                    onSetUpdateCheck = settingsViewModel::setUpdateCheck,
                                    onOpenReleasePage = openReleasePage,
                                    onOpenAbout = {
                                        if (backStack.lastOrNull() == CirrusDestination.Settings) {
                                            backStack.add(CirrusDestination.About)
                                        }
                                    },
                                )
                            }

                            entry<CirrusDestination.Widget> {
                                val settingsViewModel: SettingsViewModel = viewModel(
                                    factory = activity.defaultViewModelProviderFactory,
                                )
                                val readSettings by settingsViewModel.settings.collectAsStateWithLifecycle()
                                val settings = readSettings ?: homeState.settings
                                val previewContent = homeState.pages
                                    .firstNotNullOfOrNull { (it as? PlaceWeatherPage.Ready)?.content }
                                WidgetScreen(
                                    settings = settings,
                                    previewContent = previewContent,
                                    onBack = {
                                        if (backStack.size > 1) backStack.removeLastOrNull()
                                    },
                                    onSelectBackground = { chosen ->
                                        settingsViewModel.updateBackground { it.copy(widgetBackground = chosen) }
                                    },
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

/** Screens whose main panel grows out of the card that was tapped, and shrinks back into it. */
private val OpensFromCard =
    NavDisplay.transitionSpec { CirrusMotion.panelTransition() } +
        NavDisplay.popTransitionSpec { CirrusMotion.panelTransition() } +
        NavDisplay.predictivePopTransitionSpec { CirrusMotion.panelTransition() }
