package io.github.chiciota.cirrus.background

import io.github.chiciota.cirrus.background.notifications.NotificationCenter
import io.github.chiciota.cirrus.data.local.SettingsRepository
import io.github.chiciota.cirrus.data.repository.AlertRepository
import io.github.chiciota.cirrus.data.repository.PlaceRepository
import io.github.chiciota.cirrus.data.repository.WeatherRefreshResult
import io.github.chiciota.cirrus.data.repository.WeatherRepository
import io.github.chiciota.cirrus.domain.BackgroundPlaceSelector
import io.github.chiciota.cirrus.widget.WidgetUpdater
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** One background update: download, notify, redraw the widget. Shared by all triggers. */
@Singleton
class BackgroundRefresher @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val placeRepository: PlaceRepository,
    private val weatherRepository: WeatherRepository,
    private val alertRepository: AlertRepository,
    private val notificationCenter: NotificationCenter,
    private val widgetUpdater: WidgetUpdater,
) {
    /**
     * @param downloadLimitMillis how long the caller can wait for the network.
     * @return `false` when the data could not be downloaded, so the caller can try again later.
     */
    suspend fun run(downloadLimitMillis: Long = Long.MAX_VALUE): Boolean {
        val isDownloaded = withTimeoutOrNull(downloadLimitMillis) { download() } ?: false
        val isMorningDone = notificationCenter.deliverMorningSummaryIfDue()
        notificationCenter.announceEvents()
        widgetUpdater.updateAll()
        return isDownloaded && isMorningDone
    }

    private suspend fun download(): Boolean = coroutineScope {
        val settings = settingsRepository.settings.first()
        val place = BackgroundPlaceSelector.select(
            places = placeRepository.getPlaces(),
            fixedPlaceId = settings.background.fixedPlaceId,
        ) ?: return@coroutineScope true
        if (place.countyCode != null && settings.background.hasAnyNotification) {
            launch { alertRepository.refreshIfStale() }
        }
        weatherRepository.refreshIfStale(place, settings.weatherModel) !is WeatherRefreshResult.Error
    }
}
