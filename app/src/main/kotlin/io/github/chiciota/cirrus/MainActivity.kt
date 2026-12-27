package io.github.chiciota.cirrus

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dagger.hilt.android.AndroidEntryPoint
import io.github.chiciota.cirrus.data.local.AppLocaleManager
import io.github.chiciota.cirrus.domain.model.ThemePreference
import io.github.chiciota.cirrus.domain.model.WeatherAtmosphere
import io.github.chiciota.cirrus.ui.home.HomeScreen
import io.github.chiciota.cirrus.ui.home.HomeViewModel
import io.github.chiciota.cirrus.ui.navigation.CirrusDestination
import io.github.chiciota.cirrus.ui.places.PlacesScreen
import io.github.chiciota.cirrus.ui.places.PlacesViewModel
import io.github.chiciota.cirrus.ui.settings.SettingsScreen
import io.github.chiciota.cirrus.ui.settings.SettingsViewModel
import io.github.chiciota.cirrus.ui.theme.CirrusTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapBaseContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            CirrusApp(activity = this)
        }
    }
}

@Composable
private fun CirrusApp(activity: ComponentActivity) {
    val homeViewModel: HomeViewModel = viewModel(
        viewModelStoreOwner = activity,
        factory = activity.defaultViewModelProviderFactory,
    )
    val homeState by homeViewModel.screenState.collectAsStateWithLifecycle()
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

    CirrusTheme(
        darkTheme = darkTheme,
        atmosphere = activeAtmosphere,
    ) {
        NavDisplay(
            backStack = backStack,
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
                    )
                }

                entry<CirrusDestination.Places> {
                    val placesViewModel: PlacesViewModel = viewModel(
                        factory = activity.defaultViewModelProviderFactory,
                    )
                    val placesState by placesViewModel.uiState.collectAsStateWithLifecycle()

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
                        onDeletePlace = placesViewModel::deletePlace,
                        onRequestCurrentLocation = { fallbackName ->
                            placesViewModel.resolveAndAddCurrentLocation(fallbackName) { placeId ->
                                homeViewModel.selectPlace(placeId)
                                if (backStack.size > 1) backStack.removeLastOrNull()
                            }
                        },
                        onPermissionDenied = placesViewModel::reportPermissionDenied,
                    )
                }

                entry<CirrusDestination.Settings> {
                    val settingsViewModel: SettingsViewModel = viewModel(
                        factory = activity.defaultViewModelProviderFactory,
                    )
                    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

                    SettingsScreen(
                        settings = settings,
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
                    )
                }
            },
        )
    }
}
