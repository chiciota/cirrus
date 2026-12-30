package io.github.chiciota.cirrus.background

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.chiciota.cirrus.background.notifications.AndroidNotificationPoster
import io.github.chiciota.cirrus.data.local.LaunchTheme
import io.github.chiciota.cirrus.data.local.SettingsRepository
import io.github.chiciota.cirrus.data.repository.PlaceRepository
import io.github.chiciota.cirrus.data.repository.WeatherRepository
import io.github.chiciota.cirrus.widget.WidgetUpdater
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch

/** While the app process lives, passes every relevant change on to the schedule, the widget and Android. */
@Singleton
class BackgroundCoordinator @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val placeRepository: PlaceRepository,
    private val weatherRepository: WeatherRepository,
    private val scheduler: BackgroundScheduler,
    private val widgetUpdater: WidgetUpdater,
    private val poster: AndroidNotificationPoster,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun start() {
        scope.launch {
            settingsRepository.settings.map { it.language }.distinctUntilChanged()
                .collect { poster.ensureChannels(it) }
        }
        scope.launch {
            settingsRepository.settings.map { it.theme }.distinctUntilChanged()
                .collect { LaunchTheme.apply(context, it) }
        }
        scope.launch {
            settingsRepository.settings
                .map { it.background.copy(widgetBackground = io.github.chiciota.cirrus.domain.model.WidgetBackground.CARD) }
                .distinctUntilChanged()
                .withIndex()
                .collect { (index, background) ->
                    scheduler.sync()
                    // A new place or a new alert should not wait for the next hour.
                    if (index > 0 && (background.hasAnyNotification || widgetUpdater.hasWidgets())) {
                        scheduler.refreshNow()
                    }
                }
        }
        scope.launch {
            combine(
                settingsRepository.settings,
                placeRepository.observePlaces(),
                weatherRepository.observeForecastVersions(),
            ) { settings, places, forecasts -> Triple(settings, places, forecasts) }
                .distinctUntilChanged()
                .drop(1)
                .collect { widgetUpdater.updateAll() }
        }
    }

    /** Another font size or theme changes how much fits in a widget and how it is colored. */
    fun onConfigurationChanged() {
        scope.launch { widgetUpdater.updateAll() }
    }
}
