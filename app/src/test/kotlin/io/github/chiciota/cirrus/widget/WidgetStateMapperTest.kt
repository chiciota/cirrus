package io.github.chiciota.cirrus.widget

import io.github.chiciota.cirrus.data.remote.meteoalarm.fixtureText
import io.github.chiciota.cirrus.data.remote.meteoalarm.meteoalarmTestJson
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoForecastResponse
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoMapper
import io.github.chiciota.cirrus.domain.model.AppSettings
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.domain.model.WeatherModel
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs on the forecast captured for Bucharest on 27 December 2026, 20:45 local time. */
class WidgetStateMapperTest {

    private val settings = AppSettings()
    private val place = SavedPlace(1L, "Bucharest", 44.43, 26.10, "RO", "RO321")
    private val fetchedAt = Instant.parse("2026-12-27T18:45:00Z")
    private val forecast = OpenMeteoMapper.toDomainForecast(
        response = meteoalarmTestJson.decodeFromString<OpenMeteoForecastResponse>(
            fixtureText("forecast_bucharest_auto.json"),
        ),
        placeId = place.id,
        model = WeatherModel.AUTO,
        fetchedAtEpochMillis = fetchedAt.toEpochMilli(),
    )

    @Test
    fun freshForecastShowsMeasuredValuesAndTheNextSixHoursInLocalTime() {
        val state = map(fetchedAt) as WidgetState.Ready

        assertEquals(requireNotNull(forecast.current).temperatureC, state.temperatureC)
        assertEquals(listOf(21, 22, 23, 0, 1, 2), state.hours.map { it.hourOfDay })
        assertEquals(ZoneId.of("Europe/Bucharest"), state.zone)
        assertNull(state.outdatedSinceEpochSeconds)
    }

    @Test
    fun withoutNewDataTheWidgetMovesToTheForecastOfTheCurrentHour() {
        val now = fetchedAt.plusSeconds(3L * 3_600L)
        val state = map(now) as WidgetState.Ready
        val currentHour = forecast.hourly.last { it.epochSeconds <= now.epochSecond }

        assertEquals(currentHour.temperatureC, state.temperatureC)
        assertEquals(currentHour.weatherCode, state.weatherCode)
        assertEquals(listOf(0, 1, 2, 3, 4, 5), state.hours.map { it.hourOfDay })
        assertEquals(fetchedAt.epochSecond, state.outdatedSinceEpochSeconds)
        assertNotNull(state.summary)
    }

    @Test
    fun forecastThatNoLongerCoversTodayIsNotShownAsCurrent() {
        val state = map(fetchedAt.plusSeconds(15L * 24L * 3_600L))

        assertTrue(state is WidgetState.NoForecast)
    }

    @Test
    fun missingCityAndMissingForecastHaveTheirOwnMessages() {
        val now = fetchedAt.epochSecond

        assertTrue(WidgetStateMapper.map(settings, null, null, now) is WidgetState.NoPlace)
        assertTrue(WidgetStateMapper.map(settings, place, null, now) is WidgetState.NoForecast)
    }

    private fun map(now: Instant): WidgetState =
        WidgetStateMapper.map(settings, place, forecast, now.epochSecond)
}
