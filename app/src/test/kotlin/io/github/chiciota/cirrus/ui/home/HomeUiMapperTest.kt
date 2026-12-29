package io.github.chiciota.cirrus.ui.home

import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoAirQualityResponse
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoForecastResponse
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoMapper
import io.github.chiciota.cirrus.domain.model.LunarPhase
import io.github.chiciota.cirrus.domain.model.MetricKind
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.domain.model.SunDay
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.model.WeatherModel
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeUiMapperTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }
    private val bucharest = SavedPlace(1L, "Bucharest", 44.43, 26.10, "RO")
    private val bucharestZone = ZoneId.of("Europe/Bucharest")
    private val evening = LocalDateTime.of(2026, 12, 27, 20, 45)

    @Test
    fun allTenPlannedCardsAppearInOrderWhenEveryValueIsKnown() {
        val kinds = map(bucharestForecast(), evening).metrics.map { it.kind }

        assertEquals(MetricKind.entries - MetricKind.TEMPERATURE, kinds)
    }

    @Test
    fun pollenCardIsMissingOutsideTheCoveredArea() {
        val tokyo = forecast("forecast_tokyo_auto.json").copy(airQuality = air("air_quality_tokyo.json"))
        val content = map(tokyo, evening, SavedPlace(2L, "Tokyo", 35.68, 139.69, "JP"))

        assertFalse(content.metrics.any { it is WeatherMetricItem.Pollen })
        assertTrue(content.metrics.any { it is WeatherMetricItem.AirQuality })
    }

    @Test
    fun airQualityFallsBackToTheCurrentHourAndNotToMidnight() {
        val source = bucharestForecast()
        val hours = requireNotNull(source.airQuality).hourly.mapIndexed { index, hour ->
            hour.copy(europeanAqi = index)
        }
        val forecast = source.copy(airQuality = source.airQuality?.copy(current = null, hourly = hours))
        val now = evening.atZone(bucharestZone).toEpochSecond()
        val expected = hours.last { it.epochSeconds <= now }.europeanAqi

        val card = map(forecast, evening).metrics.filterIsInstance<WeatherMetricItem.AirQuality>().single()
        assertEquals(expected, card.europeanAqi)
        assertTrue(card.europeanAqi > 0)
    }

    @Test
    fun sunCardShowsTheNextEventThroughoutTheDay() {
        val forecast = bucharestForecast()
        val beforeDawn = sun(forecast, LocalDateTime.of(2026, 12, 27, 5, 0))
        val midday = sun(forecast, LocalDateTime.of(2026, 12, 27, 12, 0))
        val night = sun(forecast, evening)

        assertEquals(SunEvent(isSunrise = true, time = beforeDawn.sunriseTime!!), beforeDawn.nextEvent)
        assertNull(beforeDawn.daylightProgress)
        assertEquals(SunEvent(isSunrise = false, time = midday.sunsetTime!!), midday.nextEvent)
        assertEquals(0.47f, midday.daylightProgress!!, 0.05f)
        assertEquals(true, night.nextEvent?.isSunrise)
        assertNull(night.daylightProgress)
    }

    @Test
    fun polarNightHasNoInventedSunriseTime() {
        val source = bucharestForecast()
        val dark = source.copy(
            daily = source.daily.map { it.copy(sunsetEpochSeconds = it.sunriseEpochSeconds) },
        )
        val card = sun(dark, evening)

        assertEquals(SunDay.PolarNight, card.day)
        assertNull(card.sunriseTime)
        assertNull(card.nextEvent)
    }

    @Test
    fun moonCardWorksWithoutAnyForecastDataAndKnowsTheHemisphere() {
        val sydney = SavedPlace(3L, "Sydney", -33.87, 151.21, "AU")
        val moon = map(bucharestForecast(), LocalDateTime.of(2026, 12, 28, 12, 0), sydney)
            .metrics.filterIsInstance<WeatherMetricItem.Moon>().single()

        assertEquals(LunarPhase.WANING_GIBBOUS, moon.info.phase)
        assertTrue(moon.isSouthernHemisphere)
    }

    private fun sun(forecast: WeatherForecast, at: LocalDateTime): WeatherMetricItem.Sun =
        map(forecast, at).metrics.filterIsInstance<WeatherMetricItem.Sun>().single()

    private fun map(
        forecast: WeatherForecast,
        at: LocalDateTime,
        place: SavedPlace = bucharest,
    ): HomeUiState.Content = HomeUiMapper.mapToContent(
        place = place,
        storedForecast = forecast,
        nowEpochMillis = at.atZone(bucharestZone).toInstant().toEpochMilli(),
        displayZoneId = bucharestZone,
        isOffline = false,
        isRefreshing = false,
    )

    private fun bucharestForecast(): WeatherForecast =
        forecast("forecast_bucharest_auto.json").copy(airQuality = air("air_quality_bucharest.json"))

    private fun forecast(fixture: String): WeatherForecast = OpenMeteoMapper.toDomainForecast(
        response = json.decodeFromString<OpenMeteoForecastResponse>(text(fixture)),
        placeId = 1L,
        model = WeatherModel.AUTO,
        fetchedAtEpochMillis = 0L,
    )

    private fun air(fixture: String) = OpenMeteoMapper.toDomainAirQuality(
        json.decodeFromString<OpenMeteoAirQualityResponse>(text(fixture)),
    )

    private fun text(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("fixtures/$name")) { "Missing $name" }.readText()
}
