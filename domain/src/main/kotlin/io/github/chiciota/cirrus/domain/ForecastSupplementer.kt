package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.DailyWeather
import io.github.chiciota.cirrus.domain.model.HourlyWeather
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.model.WeatherModel

data class ForecastSupplement(
    val hourlyUvByEpochSeconds: Map<Long, Double> = emptyMap(),
    val hourlyVisibilityByEpochSeconds: Map<Long, Double> = emptyMap(),
    val dailyUvMaxByDateIso: Map<String, Double> = emptyMap(),
)

/**
 * Supplements only fields unsupported by a specific numerical weather model using Auto data:
 * - ECMWF: UV index (hourly & daily max) only.
 * - ICON: UV index (hourly & daily max) and visibility (hourly) only.
 * - AUTO: returned unchanged.
 *
 * Core meteorological fields (temperature, precipitation, wind, humidity, pressure, weather code)
 * and the forecast horizon (number of available hours/days) are NEVER mixed across models.
 */
object ForecastSupplementer {

    fun merge(
        primary: WeatherForecast,
        supplement: ForecastSupplement?,
    ): WeatherForecast {
        if (supplement == null || primary.model == WeatherModel.AUTO) {
            return primary
        }

        val allowUv = primary.model == WeatherModel.ECMWF || primary.model == WeatherModel.ICON
        val allowVisibility = primary.model == WeatherModel.ICON

        val mergedHourly = primary.hourly.map { hour ->
            mergeHour(
                hour = hour,
                supplement = supplement,
                allowUv = allowUv,
                allowVisibility = allowVisibility,
            )
        }

        val mergedDaily = primary.daily.map { day ->
            mergeDay(
                day = day,
                supplement = supplement,
                allowUv = allowUv,
            )
        }

        val mergedCurrent = primary.current?.let { current ->
            val currentHour = findClosestHourAtOrBefore(mergedHourly, current.epochSeconds)
            current.copy(
                uvIndex = current.uvIndex ?: if (allowUv) currentHour?.uvIndex else null,
                visibilityMeters = current.visibilityMeters
                    ?: if (allowVisibility) currentHour?.visibilityMeters else null,
                dewPointC = current.dewPointC ?: currentHour?.dewPointC,
            )
        }

        return primary.copy(
            current = mergedCurrent,
            hourly = mergedHourly,
            daily = mergedDaily,
        )
    }

    private fun mergeHour(
        hour: HourlyWeather,
        supplement: ForecastSupplement,
        allowUv: Boolean,
        allowVisibility: Boolean,
    ): HourlyWeather = hour.copy(
        uvIndex = hour.uvIndex
            ?: if (allowUv) supplement.hourlyUvByEpochSeconds[hour.epochSeconds] else null,
        visibilityMeters = hour.visibilityMeters
            ?: if (allowVisibility) supplement.hourlyVisibilityByEpochSeconds[hour.epochSeconds] else null,
    )

    private fun mergeDay(
        day: DailyWeather,
        supplement: ForecastSupplement,
        allowUv: Boolean,
    ): DailyWeather = day.copy(
        uvIndexMax = day.uvIndexMax
            ?: if (allowUv) supplement.dailyUvMaxByDateIso[day.dateIso] else null,
    )

    fun findClosestHourAtOrBefore(
        hourly: List<HourlyWeather>,
        targetEpochSeconds: Long,
    ): HourlyWeather? = hourly
        .filter { it.epochSeconds <= targetEpochSeconds }
        .maxByOrNull { it.epochSeconds }
}
