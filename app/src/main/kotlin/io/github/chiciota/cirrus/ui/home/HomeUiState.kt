package io.github.chiciota.cirrus.ui.home

import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.domain.model.WeatherAtmosphere
import io.github.chiciota.cirrus.domain.model.WeatherSummary

sealed interface HomeUiState {
    data object Empty : HomeUiState

    data class Loading(
        val cityName: String,
    ) : HomeUiState

    data class Error(
        val cityName: String,
    ) : HomeUiState

    data class Content(
        val place: SavedPlace,
        val atmosphere: WeatherAtmosphere,
        val currentTemperatureC: Double?,
        val apparentTemperatureC: Double?,
        val todayHighC: Double?,
        val todayLowC: Double?,
        val currentWeatherCode: Int?,
        val isDay: Boolean,
        val summary: WeatherSummary,
        val hourly: List<HourlyForecastItem>,
        val daily: List<DailyForecastItem>,
        val metrics: List<WeatherMetricItem>,
        val activeAlert: AlertBannerUiModel? = null,
        val isOffline: Boolean = false,
        val updatedTimeLabel: String,
        val isRefreshing: Boolean = false,
    ) : HomeUiState
}

data class AlertBannerUiModel(
    val severityLevel: Int,
    val title: String,
    val countyName: String,
    val timeWindow: String,
)

data class HourlyForecastItem(
    val epochSeconds: Long,
    val hourOfDay: Int,
    val isNow: Boolean,
    val weatherCode: Int?,
    val isDay: Boolean,
    val temperatureC: Double?,
    val precipitationProbabilityPercent: Int?,
)

data class DailyForecastItem(
    val dateIso: String,
    val isToday: Boolean,
    val weatherCode: Int?,
    val minTempC: Double?,
    val maxTempC: Double?,
    val precipitationProbabilityMaxPercent: Int?,
    val weekMinC: Double,
    val weekMaxC: Double,
)

sealed interface WeatherMetricItem {
    data class Wind(
        val speedKmh: Double,
        val gustsKmh: Double?,
    ) : WeatherMetricItem

    data class Humidity(
        val percent: Int,
        val dewPointC: Double?,
    ) : WeatherMetricItem

    data class Uv(
        val index: Double,
    ) : WeatherMetricItem

    data class Pressure(
        val hpa: Double,
    ) : WeatherMetricItem

    data class Visibility(
        val meters: Double,
    ) : WeatherMetricItem

    data class Precipitation(
        val todayTotalMm: Double,
        val maxProbabilityPercent: Int?,
    ) : WeatherMetricItem

    data class Sun(
        val sunriseTime: String,
        val sunsetTime: String,
    ) : WeatherMetricItem

    data class AirQuality(
        val europeanAqi: Int,
    ) : WeatherMetricItem
}
