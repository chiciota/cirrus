package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.CurrentWeather
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.model.WeatherModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastFreshnessTest {

    private val baseTime = 1_798_394_400_000L

    @Test
    fun missingCacheRequiresRefresh() {
        assertTrue(
            ForecastFreshness.needsRefresh(
                cachedFetchedAtEpochMillis = null,
                cachedModel = null,
                requestedModel = WeatherModel.AUTO,
                nowEpochMillis = baseTime,
            ),
        )
    }

    @Test
    fun freshCacheWithSameModelSkipsRefresh() {
        assertFalse(
            ForecastFreshness.needsRefresh(
                cachedFetchedAtEpochMillis = baseTime,
                cachedModel = WeatherModel.AUTO,
                requestedModel = WeatherModel.AUTO,
                nowEpochMillis = baseTime + ForecastFreshness.STALE_THRESHOLD_MILLIS - 1L,
            ),
        )
    }

    @Test
    fun cacheAtOrOverThirtyMinutesRequiresRefresh() {
        assertTrue(
            ForecastFreshness.needsRefresh(
                cachedFetchedAtEpochMillis = baseTime,
                cachedModel = WeatherModel.AUTO,
                requestedModel = WeatherModel.AUTO,
                nowEpochMillis = baseTime + ForecastFreshness.STALE_THRESHOLD_MILLIS,
            ),
        )
    }

    @Test
    fun switchingWeatherModelRequiresImmediateRefresh() {
        assertTrue(
            ForecastFreshness.needsRefresh(
                cachedFetchedAtEpochMillis = baseTime,
                cachedModel = WeatherModel.AUTO,
                requestedModel = WeatherModel.ECMWF,
                nowEpochMillis = baseTime + 60_000L,
            ),
        )
    }

    @Test
    fun backwardClockJumpTriggersRefresh() {
        assertTrue(
            ForecastFreshness.needsRefresh(
                cachedFetchedAtEpochMillis = baseTime,
                cachedModel = WeatherModel.ICON,
                requestedModel = WeatherModel.ICON,
                nowEpochMillis = baseTime - 5_000L,
            ),
        )
    }

    @Test
    fun measuredConditionsAreDroppedAfterNinetyMinutes() {
        val measuredAt = baseTime / 1_000L
        val forecast = WeatherForecast(
            placeId = 1L,
            model = WeatherModel.AUTO,
            fetchedAtEpochMillis = baseTime,
            timezone = "Europe/Bucharest",
            utcOffsetSeconds = 7_200,
            current = CurrentWeather(
                epochSeconds = measuredAt,
                temperatureC = 5.0,
                apparentTemperatureC = null,
                relativeHumidityPercent = null,
                isDay = true,
                precipitationMm = null,
                weatherCode = 3,
                pressureMslHpa = null,
                windSpeedKmh = null,
                windDirectionDegrees = null,
                windGustsKmh = null,
            ),
            hourly = emptyList(),
            daily = emptyList(),
        )

        assertEquals(forecast, forecast.withoutOutdatedCurrent(measuredAt + 90 * 60L))
        assertNull(forecast.withoutOutdatedCurrent(measuredAt + 90 * 60L + 1L).current)
    }
}
