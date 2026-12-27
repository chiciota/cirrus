package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.CurrentWeather
import io.github.chiciota.cirrus.domain.model.DailyWeather
import io.github.chiciota.cirrus.domain.model.HourlyWeather
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.model.WeatherModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ForecastSupplementerTest {

    @Test
    fun autoModelIsReturnedUnchanged() {
        val primary = sampleForecast(model = WeatherModel.AUTO, uv = null, visibility = null)
        val supplement = ForecastSupplement(
            hourlyUvByEpochSeconds = mapOf(3_600L to 5.5),
            hourlyVisibilityByEpochSeconds = mapOf(3_600L to 12_000.0),
            dailyUvMaxByDateIso = mapOf("2026-12-27" to 6.0),
        )

        val merged = ForecastSupplementer.merge(primary, supplement)

        assertEquals(primary, merged)
    }

    @Test
    fun ecmwfSupplementsOnlyUvAndNeverVisibilityTemperatureOrRain() {
        val primary = sampleForecast(model = WeatherModel.ECMWF, uv = null, visibility = null)
        val supplement = ForecastSupplement(
            hourlyUvByEpochSeconds = mapOf(3_600L to 4.2, 7_200L to 5.0),
            hourlyVisibilityByEpochSeconds = mapOf(3_600L to 20_000.0),
            dailyUvMaxByDateIso = mapOf("2026-12-27" to 4.5, "2026-12-28" to 3.0),
        )

        val merged = ForecastSupplementer.merge(primary, supplement)

        assertEquals(1, merged.hourly.size)
        assertEquals(1, merged.daily.size)
        assertEquals(4.2, merged.hourly.first().uvIndex!!, 0.0)
        assertNull(merged.hourly.first().visibilityMeters)
        assertEquals(4.5, merged.daily.first().uvIndexMax!!, 0.0)
        assertEquals(4.2, merged.current?.uvIndex!!, 0.0)
        assertNull(merged.current?.visibilityMeters)
        assertEquals(primary.hourly.first().temperatureC, merged.hourly.first().temperatureC)
        assertEquals(primary.hourly.first().precipitationMm, merged.hourly.first().precipitationMm)
    }

    @Test
    fun iconSupplementsUvAndVisibilityWithoutExtendingHorizon() {
        val primary = sampleForecast(model = WeatherModel.ICON, uv = null, visibility = null)
        val supplement = ForecastSupplement(
            hourlyUvByEpochSeconds = mapOf(3_600L to 3.1, 7_200L to 6.0),
            hourlyVisibilityByEpochSeconds = mapOf(3_600L to 14_500.0, 7_200L to 10_000.0),
            dailyUvMaxByDateIso = mapOf("2026-12-27" to 3.5, "2026-12-28" to 4.0),
        )

        val merged = ForecastSupplementer.merge(primary, supplement)

        assertEquals(1, merged.hourly.size)
        assertEquals(1, merged.daily.size)
        assertEquals(3.1, merged.hourly.first().uvIndex!!, 0.0)
        assertEquals(14_500.0, merged.hourly.first().visibilityMeters!!, 0.0)
        assertEquals(3.5, merged.daily.first().uvIndexMax!!, 0.0)
        assertEquals(3.1, merged.current?.uvIndex!!, 0.0)
        assertEquals(14_500.0, merged.current?.visibilityMeters!!, 0.0)
        assertEquals(primary.hourly.first().temperatureC, merged.hourly.first().temperatureC)
        assertEquals(primary.hourly.first().precipitationMm, merged.hourly.first().precipitationMm)
    }

    @Test
    fun nullSupplementPreservesPrimaryForecastIntact() {
        val primary = sampleForecast(model = WeatherModel.ICON, uv = null, visibility = null)
        val merged = ForecastSupplementer.merge(primary, supplement = null)
        assertEquals(primary, merged)
    }

    private fun sampleForecast(
        model: WeatherModel,
        uv: Double?,
        visibility: Double?,
    ): WeatherForecast = WeatherForecast(
        placeId = 1L,
        model = model,
        fetchedAtEpochMillis = 1_000L,
        timezone = "Europe/Bucharest",
        utcOffsetSeconds = 7_200,
        current = CurrentWeather(
            epochSeconds = 4_500L,
            temperatureC = 5.5,
            apparentTemperatureC = 3.0,
            relativeHumidityPercent = 80,
            isDay = true,
            precipitationMm = 0.4,
            weatherCode = 61,
            pressureMslHpa = 1015.0,
            windSpeedKmh = 12.0,
            windDirectionDegrees = 180,
            windGustsKmh = 20.0,
            dewPointC = 2.0,
            visibilityMeters = visibility,
            uvIndex = uv,
        ),
        hourly = listOf(
            HourlyWeather(
                epochSeconds = 3_600L,
                temperatureC = 5.5,
                relativeHumidityPercent = 80,
                dewPointC = 2.0,
                apparentTemperatureC = 3.0,
                precipitationProbabilityPercent = 65,
                precipitationMm = 0.4,
                weatherCode = 61,
                pressureMslHpa = 1015.0,
                visibilityMeters = visibility,
                windSpeedKmh = 12.0,
                windDirectionDegrees = 180,
                windGustsKmh = 20.0,
                uvIndex = uv,
                isDay = true,
            ),
        ),
        daily = listOf(
            DailyWeather(
                dateIso = "2026-12-27",
                weatherCode = 61,
                temperatureMaxC = 8.0,
                temperatureMinC = 1.0,
                sunriseEpochSeconds = 1_000L,
                sunsetEpochSeconds = 2_000L,
                uvIndexMax = uv,
                precipitationSumMm = 2.5,
                precipitationProbabilityMaxPercent = 70,
                windSpeedMaxKmh = 15.0,
                windGustsMaxKmh = 25.0,
            ),
        ),
    )
}
