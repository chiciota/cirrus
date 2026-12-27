package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.WeatherModel
import org.junit.Assert.assertFalse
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
}
