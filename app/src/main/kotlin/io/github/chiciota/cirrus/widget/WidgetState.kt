package io.github.chiciota.cirrus.widget

import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoTimeParser
import io.github.chiciota.cirrus.data.repository.PlaceRepository
import io.github.chiciota.cirrus.data.repository.WeatherRepository
import io.github.chiciota.cirrus.data.local.SettingsRepository
import io.github.chiciota.cirrus.domain.BackgroundPlaceSelector
import io.github.chiciota.cirrus.domain.ForecastSupplementer
import io.github.chiciota.cirrus.domain.SummaryEngine
import io.github.chiciota.cirrus.domain.model.AppSettings
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.model.WeatherSummary
import io.github.chiciota.cirrus.domain.withoutOutdatedCurrent
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

data class WidgetHour(
    val hourOfDay: Int,
    val temperatureC: Double?,
    val weatherCode: Int?,
    val isDay: Boolean,
)

/** Everything a widget shows, before it is turned into text in the chosen language. */
sealed interface WidgetState {
    val settings: AppSettings

    data class NoPlace(override val settings: AppSettings) : WidgetState

    /** The place was never downloaded, or its forecast is so old that it no longer covers today. */
    data class NoForecast(override val settings: AppSettings, val place: SavedPlace) : WidgetState

    data class Ready(
        override val settings: AppSettings,
        val place: SavedPlace,
        val zone: ZoneId,
        val nowEpochSeconds: Long,
        val temperatureC: Double?,
        val weatherCode: Int?,
        val isDay: Boolean,
        val summary: WeatherSummary,
        val hours: List<WidgetHour>,
        /** Set when the data is old enough that the reader should know. */
        val outdatedSinceEpochSeconds: Long?,
    ) : WidgetState
}

object WidgetStateMapper {

    const val MAX_HOURS = 6
    private const val HOUR_SECONDS = 3_600L
    private const val OUTDATED_AFTER_SECONDS = 2L * HOUR_SECONDS

    fun map(
        settings: AppSettings,
        place: SavedPlace?,
        forecast: WeatherForecast?,
        nowEpochSeconds: Long,
    ): WidgetState {
        if (place == null) return WidgetState.NoPlace(settings)
        val recent = forecast?.withoutOutdatedCurrent(nowEpochSeconds)
        val currentHour = recent?.let {
            ForecastSupplementer.findClosestHourAtOrBefore(it.hourly, nowEpochSeconds)
        }?.takeIf { nowEpochSeconds - it.epochSeconds < HOUR_SECONDS }
        if (recent == null || (recent.current == null && currentHour == null)) {
            return WidgetState.NoForecast(settings, place)
        }

        val zone = OpenMeteoTimeParser.resolveZoneId(recent.timezone, recent.utcOffsetSeconds)
        val fetchedAt = recent.fetchedAtEpochMillis / 1_000L
        return WidgetState.Ready(
            settings = settings,
            place = place,
            zone = zone,
            nowEpochSeconds = nowEpochSeconds,
            temperatureC = recent.current?.temperatureC ?: currentHour?.temperatureC,
            weatherCode = recent.current?.weatherCode ?: currentHour?.weatherCode,
            isDay = recent.current?.isDay ?: currentHour?.isDay ?: true,
            summary = SummaryEngine.generate(recent, nowEpochSeconds),
            hours = recent.hourly
                .filter { it.epochSeconds > nowEpochSeconds }
                .sortedBy { it.epochSeconds }
                .take(MAX_HOURS)
                .map { hour ->
                    WidgetHour(
                        hourOfDay = Instant.ofEpochSecond(hour.epochSeconds).atZone(zone).hour,
                        temperatureC = hour.temperatureC,
                        weatherCode = hour.weatherCode,
                        isDay = hour.isDay ?: true,
                    )
                },
            outdatedSinceEpochSeconds = fetchedAt.takeIf { nowEpochSeconds - it > OUTDATED_AFTER_SECONDS },
        )
    }
}

/** Reads the widget content from Room, so a widget never waits for the network. */
class WidgetStateLoader @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val placeRepository: PlaceRepository,
    private val weatherRepository: WeatherRepository,
    private val clock: Clock,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(): Flow<WidgetState> = combine(
        settingsRepository.settings,
        placeRepository.observePlaces(),
    ) { settings, places ->
        settings to BackgroundPlaceSelector.select(places, settings.background.fixedPlaceId)
    }
        .distinctUntilChanged()
        .flatMapLatest { (settings, place) ->
            val forecasts = place?.let { weatherRepository.observeForecast(it.id) } ?: flowOf(null)
            forecasts.map { forecast ->
                WidgetStateMapper.map(settings, place, forecast, clock.instant().epochSecond)
            }
        }
}
