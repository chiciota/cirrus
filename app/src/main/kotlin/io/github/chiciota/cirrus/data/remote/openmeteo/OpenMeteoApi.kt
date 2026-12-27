package io.github.chiciota.cirrus.data.remote.openmeteo

import io.github.chiciota.cirrus.domain.model.WeatherModel
import retrofit2.http.GET
import retrofit2.http.Query

object OpenMeteoParams {
    const val FORECAST_BASE_URL = "https://api.open-meteo.com/"
    const val AIR_QUALITY_BASE_URL = "https://air-quality-api.open-meteo.com/"
    const val GEOCODING_BASE_URL = "https://geocoding-api.open-meteo.com/"

    const val PAST_DAYS = 1
    const val FORECAST_DAYS = 10
    const val AIR_QUALITY_FORECAST_DAYS = 3
    const val TIMEZONE_AUTO = "auto"

    const val CURRENT_FIELDS =
        "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation," +
            "weather_code,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m"

    const val HOURLY_FIELDS =
        "temperature_2m,relative_humidity_2m,dew_point_2m,apparent_temperature," +
            "precipitation_probability,precipitation,weather_code,pressure_msl,visibility," +
            "wind_speed_10m,wind_direction_10m,wind_gusts_10m,uv_index,is_day"

    const val DAILY_FIELDS =
        "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max," +
            "precipitation_sum,precipitation_probability_max,wind_speed_10m_max,wind_gusts_10m_max"

    const val SUPPLEMENT_HOURLY_ECMWF = "uv_index"
    const val SUPPLEMENT_HOURLY_ICON = "uv_index,visibility"
    const val SUPPLEMENT_DAILY = "uv_index_max"

    const val AIR_QUALITY_CURRENT_FIELDS =
        "european_aqi,us_aqi,pm10,pm2_5,carbon_monoxide,nitrogen_dioxide,sulphur_dioxide,ozone," +
            "alder_pollen,birch_pollen,grass_pollen,mugwort_pollen,olive_pollen,ragweed_pollen"

    const val AIR_QUALITY_HOURLY_FIELDS =
        "european_aqi,us_aqi,pm10,pm2_5,nitrogen_dioxide,ozone," +
            "alder_pollen,birch_pollen,grass_pollen,mugwort_pollen,olive_pollen,ragweed_pollen"
}

fun WeatherModel.toOpenMeteoModelParam(): String? = when (this) {
    WeatherModel.AUTO -> null
    WeatherModel.ECMWF -> "ecmwf_ifs"
    WeatherModel.ICON -> "icon_seamless"
}

interface OpenMeteoForecastApi {
    @GET("v1/forecast")
    suspend fun getForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("past_days") pastDays: Int = OpenMeteoParams.PAST_DAYS,
        @Query("forecast_days") forecastDays: Int = OpenMeteoParams.FORECAST_DAYS,
        @Query("timezone") timezone: String = OpenMeteoParams.TIMEZONE_AUTO,
        @Query("current") current: String = OpenMeteoParams.CURRENT_FIELDS,
        @Query("hourly") hourly: String = OpenMeteoParams.HOURLY_FIELDS,
        @Query("daily") daily: String = OpenMeteoParams.DAILY_FIELDS,
        @Query("models") models: String? = null,
    ): OpenMeteoForecastResponse

    @GET("v1/forecast")
    suspend fun getAutoSupplement(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("hourly") hourly: String,
        @Query("daily") daily: String = OpenMeteoParams.SUPPLEMENT_DAILY,
        @Query("past_days") pastDays: Int = OpenMeteoParams.PAST_DAYS,
        @Query("forecast_days") forecastDays: Int = OpenMeteoParams.FORECAST_DAYS,
        @Query("timezone") timezone: String = OpenMeteoParams.TIMEZONE_AUTO,
    ): OpenMeteoForecastResponse
}

interface OpenMeteoAirQualityApi {
    @GET("v1/air-quality")
    suspend fun getAirQuality(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("timezone") timezone: String = OpenMeteoParams.TIMEZONE_AUTO,
        @Query("forecast_days") forecastDays: Int = OpenMeteoParams.AIR_QUALITY_FORECAST_DAYS,
        @Query("current") current: String = OpenMeteoParams.AIR_QUALITY_CURRENT_FIELDS,
        @Query("hourly") hourly: String = OpenMeteoParams.AIR_QUALITY_HOURLY_FIELDS,
    ): OpenMeteoAirQualityResponse
}

interface OpenMeteoGeocodingApi {
    @GET("v1/search")
    suspend fun searchCities(
        @Query("name") query: String,
        @Query("count") count: Int = 10,
        @Query("language") language: String = "en",
        @Query("format") format: String = "json",
    ): OpenMeteoGeocodingResponse
}
