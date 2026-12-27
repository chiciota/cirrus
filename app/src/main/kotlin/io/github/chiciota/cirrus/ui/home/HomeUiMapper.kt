package io.github.chiciota.cirrus.ui.home

import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoTimeParser
import io.github.chiciota.cirrus.domain.ForecastSupplementer
import io.github.chiciota.cirrus.domain.SummaryEngine
import io.github.chiciota.cirrus.domain.WeatherAtmosphereClassifier
import io.github.chiciota.cirrus.domain.model.DailyWeather
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object HomeUiMapper {

    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun mapToContent(
        place: SavedPlace,
        forecast: WeatherForecast,
        nowEpochMillis: Long,
        displayZoneId: ZoneId,
        isOffline: Boolean,
        isRefreshing: Boolean,
        activeAlert: AlertBannerUiModel? = null,
    ): HomeUiState.Content {
        val nowEpochSeconds = nowEpochMillis / 1_000L
        val cityZone = OpenMeteoTimeParser.resolveZoneId(forecast.timezone, forecast.utcOffsetSeconds)
        val localNow = Instant.ofEpochSecond(nowEpochSeconds).atZone(cityZone)
        val todayDate = localNow.toLocalDate()
        val todayIso = todayDate.toString()

        val atmosphere = WeatherAtmosphereClassifier.classify(forecast, nowEpochSeconds)
        val summary = SummaryEngine.generate(forecast, nowEpochSeconds)

        val currentHourStart = localNow.truncatedTo(ChronoUnit.HOURS).toEpochSecond()
        val currentHourSlot = ForecastSupplementer.findClosestHourAtOrBefore(
            forecast.hourly,
            nowEpochSeconds,
        )

        val next24Hours = forecast.hourly
            .filter { it.epochSeconds >= currentHourStart }
            .sortedBy { it.epochSeconds }
            .take(24)
            .mapIndexed { index, hour ->
                val zoned = Instant.ofEpochSecond(hour.epochSeconds).atZone(cityZone)
                HourlyForecastItem(
                    epochSeconds = hour.epochSeconds,
                    hourOfDay = zoned.hour,
                    isNow = index == 0 && hour.epochSeconds == currentHourStart,
                    weatherCode = hour.weatherCode,
                    isDay = hour.isDay ?: true,
                    temperatureC = hour.temperatureC,
                    precipitationProbabilityPercent = hour.precipitationProbabilityPercent,
                )
            }

        val upcomingDaily = forecast.daily.filter { day ->
            val parsed = parseLocalDateOrNull(day.dateIso)
            parsed == null || !parsed.isBefore(todayDate)
        }
        val weekMin = upcomingDaily.mapNotNull { it.temperatureMinC }.minOrNull() ?: 0.0
        val weekMax = upcomingDaily.mapNotNull { it.temperatureMaxC }.maxOrNull() ?: 10.0

        val dailyItems = upcomingDaily.map { day ->
            DailyForecastItem(
                dateIso = day.dateIso,
                isToday = day.dateIso == todayIso,
                weatherCode = day.weatherCode,
                minTempC = day.temperatureMinC,
                maxTempC = day.temperatureMaxC,
                precipitationProbabilityMaxPercent = day.precipitationProbabilityMaxPercent,
                weekMinC = weekMin,
                weekMaxC = weekMax,
            )
        }

        val todayDaily = forecast.daily.firstOrNull { it.dateIso == todayIso }
        val metrics = buildMetrics(
            forecast = forecast,
            currentHourSlot = currentHourSlot,
            todayDaily = todayDaily,
            cityZone = cityZone,
        )

        val updatedLabel = Instant.ofEpochMilli(forecast.fetchedAtEpochMillis)
            .atZone(displayZoneId)
            .format(timeFormatter)

        val current = forecast.current
        return HomeUiState.Content(
            place = place,
            atmosphere = atmosphere,
            currentTemperatureC = current?.temperatureC ?: currentHourSlot?.temperatureC,
            apparentTemperatureC = current?.apparentTemperatureC ?: currentHourSlot?.apparentTemperatureC,
            todayHighC = todayDaily?.temperatureMaxC,
            todayLowC = todayDaily?.temperatureMinC,
            currentWeatherCode = current?.weatherCode ?: currentHourSlot?.weatherCode,
            isDay = current?.isDay ?: currentHourSlot?.isDay ?: true,
            summary = summary,
            hourly = next24Hours,
            daily = dailyItems,
            metrics = metrics,
            activeAlert = activeAlert,
            isOffline = isOffline,
            updatedTimeLabel = updatedLabel,
            isRefreshing = isRefreshing,
        )
    }

    private fun buildMetrics(
        forecast: WeatherForecast,
        currentHourSlot: io.github.chiciota.cirrus.domain.model.HourlyWeather?,
        todayDaily: DailyWeather?,
        cityZone: ZoneId,
    ): List<WeatherMetricItem> = buildList {
        val current = forecast.current

        val windSpeed = current?.windSpeedKmh ?: currentHourSlot?.windSpeedKmh
        if (windSpeed != null) {
            add(
                WeatherMetricItem.Wind(
                    speedKmh = windSpeed,
                    gustsKmh = current?.windGustsKmh ?: currentHourSlot?.windGustsKmh,
                ),
            )
        }

        val humidity = current?.relativeHumidityPercent ?: currentHourSlot?.relativeHumidityPercent
        if (humidity != null) {
            add(
                WeatherMetricItem.Humidity(
                    percent = humidity,
                    dewPointC = current?.dewPointC ?: currentHourSlot?.dewPointC,
                ),
            )
        }

        val uv = current?.uvIndex ?: currentHourSlot?.uvIndex ?: todayDaily?.uvIndexMax
        if (uv != null) {
            add(WeatherMetricItem.Uv(index = uv))
        }

        val pressure = current?.pressureMslHpa ?: currentHourSlot?.pressureMslHpa
        if (pressure != null) {
            add(WeatherMetricItem.Pressure(hpa = pressure))
        }

        val visibility = current?.visibilityMeters ?: currentHourSlot?.visibilityMeters
        if (visibility != null) {
            add(WeatherMetricItem.Visibility(meters = visibility))
        }

        val precipSum = todayDaily?.precipitationSumMm
        if (precipSum != null) {
            add(
                WeatherMetricItem.Precipitation(
                    todayTotalMm = precipSum,
                    maxProbabilityPercent = todayDaily.precipitationProbabilityMaxPercent,
                ),
            )
        }

        val sunrise = todayDaily?.sunriseEpochSeconds
        val sunset = todayDaily?.sunsetEpochSeconds
        if (sunrise != null && sunset != null) {
            add(
                WeatherMetricItem.Sun(
                    sunriseTime = Instant.ofEpochSecond(sunrise).atZone(cityZone).format(timeFormatter),
                    sunsetTime = Instant.ofEpochSecond(sunset).atZone(cityZone).format(timeFormatter),
                ),
            )
        }

        val euAqi = forecast.airQuality?.current?.europeanAqi
            ?: forecast.airQuality?.hourly?.firstOrNull()?.europeanAqi
        if (euAqi != null) {
            add(WeatherMetricItem.AirQuality(europeanAqi = euAqi))
        }
    }

    private fun parseLocalDateOrNull(iso: String): LocalDate? = try {
        LocalDate.parse(iso)
    } catch (_: Exception) {
        null
    }
}
