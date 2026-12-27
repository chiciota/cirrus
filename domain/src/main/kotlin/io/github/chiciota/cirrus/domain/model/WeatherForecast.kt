package io.github.chiciota.cirrus.domain.model

data class WeatherForecast(
    val placeId: Long,
    val model: WeatherModel,
    val fetchedAtEpochMillis: Long,
    val timezone: String,
    val utcOffsetSeconds: Int,
    val current: CurrentWeather?,
    val hourly: List<HourlyWeather>,
    val daily: List<DailyWeather>,
    val airQuality: AirQuality? = null,
)

data class CurrentWeather(
    val epochSeconds: Long,
    val temperatureC: Double?,
    val apparentTemperatureC: Double?,
    val relativeHumidityPercent: Int?,
    val isDay: Boolean?,
    val precipitationMm: Double?,
    val weatherCode: Int?,
    val pressureMslHpa: Double?,
    val windSpeedKmh: Double?,
    val windDirectionDegrees: Int?,
    val windGustsKmh: Double?,
    val dewPointC: Double? = null,
    val visibilityMeters: Double? = null,
    val uvIndex: Double? = null,
)

data class HourlyWeather(
    val epochSeconds: Long,
    val temperatureC: Double?,
    val relativeHumidityPercent: Int?,
    val dewPointC: Double?,
    val apparentTemperatureC: Double?,
    val precipitationProbabilityPercent: Int?,
    val precipitationMm: Double?,
    val weatherCode: Int?,
    val pressureMslHpa: Double?,
    val visibilityMeters: Double?,
    val windSpeedKmh: Double?,
    val windDirectionDegrees: Int?,
    val windGustsKmh: Double?,
    val uvIndex: Double?,
    val isDay: Boolean?,
)

data class DailyWeather(
    val dateIso: String,
    val weatherCode: Int?,
    val temperatureMaxC: Double?,
    val temperatureMinC: Double?,
    val sunriseEpochSeconds: Long?,
    val sunsetEpochSeconds: Long?,
    val uvIndexMax: Double?,
    val precipitationSumMm: Double?,
    val precipitationProbabilityMaxPercent: Int?,
    val windSpeedMaxKmh: Double?,
    val windGustsMaxKmh: Double?,
)

data class AirQuality(
    val current: CurrentAirQuality?,
    val hourly: List<HourlyAirQuality>,
)

data class CurrentAirQuality(
    val epochSeconds: Long,
    val europeanAqi: Int?,
    val usAqi: Int?,
    val pm10: Double?,
    val pm25: Double?,
    val carbonMonoxide: Double?,
    val nitrogenDioxide: Double?,
    val sulphurDioxide: Double?,
    val ozone: Double?,
    val pollen: PollenLevels,
)

data class HourlyAirQuality(
    val epochSeconds: Long,
    val europeanAqi: Int?,
    val usAqi: Int?,
    val pm10: Double?,
    val pm25: Double?,
    val nitrogenDioxide: Double?,
    val ozone: Double?,
    val pollen: PollenLevels,
)

data class PollenLevels(
    val alder: Double?,
    val birch: Double?,
    val grass: Double?,
    val mugwort: Double?,
    val olive: Double?,
    val ragweed: Double?,
) {
    fun hasAnyData(): Boolean =
        alder != null ||
            birch != null ||
            grass != null ||
            mugwort != null ||
            olive != null ||
            ragweed != null
}

data class GeocodingPlace(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val countryCode: String?,
    val country: String?,
    val admin1: String?,
    val admin2: String?,
    val timezone: String?,
    val population: Int?,
)
