package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.TimeOfDayBucket
import io.github.chiciota.cirrus.domain.model.WeatherAtmosphere
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.model.WeatherVisualGroup
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

object WeatherAtmosphereClassifier {

    private const val PRE_TWILIGHT_SECONDS = 45L * 60L
    private const val POST_TWILIGHT_SECONDS = 75L * 60L

    fun classifyWeatherCode(weatherCode: Int?): WeatherVisualGroup = when (weatherCode) {
        0, 1 -> WeatherVisualGroup.CLEAR
        2, 3 -> WeatherVisualGroup.CLOUDY
        45, 48 -> WeatherVisualGroup.FOG
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 71, 73, 75, 77, 80, 81, 82, 85, 86 ->
            WeatherVisualGroup.PRECIPITATION
        95, 96, 99 -> WeatherVisualGroup.STORM
        else -> WeatherVisualGroup.CLOUDY
    }

    fun classifyTimeOfDay(
        nowEpochSeconds: Long,
        sunriseEpochSeconds: Long?,
        sunsetEpochSeconds: Long?,
        timezone: String,
        utcOffsetSeconds: Int,
    ): TimeOfDayBucket {
        if (sunriseEpochSeconds != null && sunsetEpochSeconds != null && sunriseEpochSeconds < sunsetEpochSeconds) {
            val dawnStart = sunriseEpochSeconds - PRE_TWILIGHT_SECONDS
            val dayStart = sunriseEpochSeconds + POST_TWILIGHT_SECONDS
            val duskStart = sunsetEpochSeconds - POST_TWILIGHT_SECONDS
            val nightStart = sunsetEpochSeconds + PRE_TWILIGHT_SECONDS

            return when {
                nowEpochSeconds in dawnStart until dayStart -> TimeOfDayBucket.DAWN
                nowEpochSeconds in dayStart until duskStart -> TimeOfDayBucket.DAY
                nowEpochSeconds in duskStart until nightStart -> TimeOfDayBucket.DUSK
                else -> TimeOfDayBucket.NIGHT
            }
        }

        val zone = resolveZoneId(timezone, utcOffsetSeconds)
        val localHour = Instant.ofEpochSecond(nowEpochSeconds).atZone(zone).hour
        return when (localHour) {
            in 5..7 -> TimeOfDayBucket.DAWN
            in 8..17 -> TimeOfDayBucket.DAY
            in 18..20 -> TimeOfDayBucket.DUSK
            else -> TimeOfDayBucket.NIGHT
        }
    }

    fun classify(
        forecast: WeatherForecast,
        nowEpochSeconds: Long,
    ): WeatherAtmosphere {
        val zone = resolveZoneId(forecast.timezone, forecast.utcOffsetSeconds)
        val todayIso = Instant.ofEpochSecond(nowEpochSeconds).atZone(zone).toLocalDate().toString()
        val todayDaily = forecast.daily.firstOrNull { it.dateIso == todayIso }

        val weatherCode = forecast.current?.weatherCode
            ?: ForecastSupplementer.findClosestHourAtOrBefore(forecast.hourly, nowEpochSeconds)?.weatherCode

        return WeatherAtmosphere(
            group = classifyWeatherCode(weatherCode),
            timeOfDay = classifyTimeOfDay(
                nowEpochSeconds = nowEpochSeconds,
                sunriseEpochSeconds = todayDaily?.sunriseEpochSeconds,
                sunsetEpochSeconds = todayDaily?.sunsetEpochSeconds,
                timezone = forecast.timezone,
                utcOffsetSeconds = forecast.utcOffsetSeconds,
            ),
        )
    }

    private fun resolveZoneId(timezone: String, utcOffsetSeconds: Int): ZoneId = try {
        if (timezone.isNotBlank()) ZoneId.of(timezone) else ZoneOffset.ofTotalSeconds(utcOffsetSeconds)
    } catch (_: Exception) {
        ZoneOffset.ofTotalSeconds(utcOffsetSeconds)
    }
}
