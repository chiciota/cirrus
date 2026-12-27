package io.github.chiciota.cirrus.data.remote.openmeteo

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OpenMeteoForecastResponse(
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("utc_offset_seconds")
    val utcOffsetSeconds: Int = 0,
    val timezone: String = "UTC",
    val current: OpenMeteoCurrentDto? = null,
    val hourly: OpenMeteoHourlyDto? = null,
    val daily: OpenMeteoDailyDto? = null,
)

@Serializable
data class OpenMeteoCurrentDto(
    val time: String? = null,
    @SerialName("temperature_2m")
    val temperature2m: Double? = null,
    @SerialName("relative_humidity_2m")
    val relativeHumidity2m: Int? = null,
    @SerialName("apparent_temperature")
    val apparentTemperature: Double? = null,
    @SerialName("is_day")
    val isDay: Int? = null,
    val precipitation: Double? = null,
    @SerialName("weather_code")
    val weatherCode: Int? = null,
    @SerialName("pressure_msl")
    val pressureMsl: Double? = null,
    @SerialName("wind_speed_10m")
    val windSpeed10m: Double? = null,
    @SerialName("wind_direction_10m")
    val windDirection10m: Int? = null,
    @SerialName("wind_gusts_10m")
    val windGusts10m: Double? = null,
)

@Serializable
data class OpenMeteoHourlyDto(
    val time: List<String> = emptyList(),
    @SerialName("temperature_2m")
    val temperature2m: List<Double?> = emptyList(),
    @SerialName("relative_humidity_2m")
    val relativeHumidity2m: List<Int?> = emptyList(),
    @SerialName("dew_point_2m")
    val dewPoint2m: List<Double?> = emptyList(),
    @SerialName("apparent_temperature")
    val apparentTemperature: List<Double?> = emptyList(),
    @SerialName("precipitation_probability")
    val precipitationProbability: List<Int?> = emptyList(),
    val precipitation: List<Double?> = emptyList(),
    @SerialName("weather_code")
    val weatherCode: List<Int?> = emptyList(),
    @SerialName("pressure_msl")
    val pressureMsl: List<Double?> = emptyList(),
    val visibility: List<Double?> = emptyList(),
    @SerialName("wind_speed_10m")
    val windSpeed10m: List<Double?> = emptyList(),
    @SerialName("wind_direction_10m")
    val windDirection10m: List<Int?> = emptyList(),
    @SerialName("wind_gusts_10m")
    val windGusts10m: List<Double?> = emptyList(),
    @SerialName("uv_index")
    val uvIndex: List<Double?> = emptyList(),
    @SerialName("is_day")
    val isDay: List<Int?> = emptyList(),
)

@Serializable
data class OpenMeteoDailyDto(
    val time: List<String> = emptyList(),
    @SerialName("weather_code")
    val weatherCode: List<Int?> = emptyList(),
    @SerialName("temperature_2m_max")
    val temperature2mMax: List<Double?> = emptyList(),
    @SerialName("temperature_2m_min")
    val temperature2mMin: List<Double?> = emptyList(),
    val sunrise: List<String?> = emptyList(),
    val sunset: List<String?> = emptyList(),
    @SerialName("uv_index_max")
    val uvIndexMax: List<Double?> = emptyList(),
    @SerialName("precipitation_sum")
    val precipitationSum: List<Double?> = emptyList(),
    @SerialName("precipitation_probability_max")
    val precipitationProbabilityMax: List<Int?> = emptyList(),
    @SerialName("wind_speed_10m_max")
    val windSpeed10mMax: List<Double?> = emptyList(),
    @SerialName("wind_gusts_10m_max")
    val windGusts10mMax: List<Double?> = emptyList(),
)

@Serializable
data class OpenMeteoAirQualityResponse(
    @SerialName("utc_offset_seconds")
    val utcOffsetSeconds: Int = 0,
    val timezone: String = "UTC",
    val current: OpenMeteoAirQualityCurrentDto? = null,
    val hourly: OpenMeteoAirQualityHourlyDto? = null,
)

@Serializable
data class OpenMeteoAirQualityCurrentDto(
    val time: String? = null,
    @SerialName("european_aqi")
    val europeanAqi: Int? = null,
    @SerialName("us_aqi")
    val usAqi: Int? = null,
    val pm10: Double? = null,
    @SerialName("pm2_5")
    val pm25: Double? = null,
    @SerialName("carbon_monoxide")
    val carbonMonoxide: Double? = null,
    @SerialName("nitrogen_dioxide")
    val nitrogenDioxide: Double? = null,
    @SerialName("sulphur_dioxide")
    val sulphurDioxide: Double? = null,
    val ozone: Double? = null,
    @SerialName("alder_pollen")
    val alderPollen: Double? = null,
    @SerialName("birch_pollen")
    val birchPollen: Double? = null,
    @SerialName("grass_pollen")
    val grassPollen: Double? = null,
    @SerialName("mugwort_pollen")
    val mugwortPollen: Double? = null,
    @SerialName("olive_pollen")
    val olivePollen: Double? = null,
    @SerialName("ragweed_pollen")
    val ragweedPollen: Double? = null,
)

@Serializable
data class OpenMeteoAirQualityHourlyDto(
    val time: List<String> = emptyList(),
    @SerialName("european_aqi")
    val europeanAqi: List<Int?> = emptyList(),
    @SerialName("us_aqi")
    val usAqi: List<Int?> = emptyList(),
    val pm10: List<Double?> = emptyList(),
    @SerialName("pm2_5")
    val pm25: List<Double?> = emptyList(),
    @SerialName("nitrogen_dioxide")
    val nitrogenDioxide: List<Double?> = emptyList(),
    val ozone: List<Double?> = emptyList(),
    @SerialName("alder_pollen")
    val alderPollen: List<Double?> = emptyList(),
    @SerialName("birch_pollen")
    val birchPollen: List<Double?> = emptyList(),
    @SerialName("grass_pollen")
    val grassPollen: List<Double?> = emptyList(),
    @SerialName("mugwort_pollen")
    val mugwortPollen: List<Double?> = emptyList(),
    @SerialName("olive_pollen")
    val olivePollen: List<Double?> = emptyList(),
    @SerialName("ragweed_pollen")
    val ragweedPollen: List<Double?> = emptyList(),
)

@Serializable
data class OpenMeteoGeocodingResponse(
    val results: List<OpenMeteoGeocodingResultDto>? = null,
)

@Serializable
data class OpenMeteoGeocodingResultDto(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    @SerialName("country_code")
    val countryCode: String? = null,
    val country: String? = null,
    val admin1: String? = null,
    val admin2: String? = null,
    val timezone: String? = null,
    val population: Int? = null,
)
