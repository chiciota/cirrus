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
import kotlin.math.roundToInt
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
    fun airQualityMovesOnWithTheHourLikeItsChart() {
        val source = bucharestForecast()
        val air = requireNotNull(source.airQuality)
        val measured = requireNotNull(air.current).copy(europeanAqi = 60)
        fun cardWhenMeasured(secondsAgo: Long): Int {
            val now = evening.atZone(bucharestZone).toEpochSecond()
            val forecast = source.copy(
                airQuality = air.copy(
                    current = measured.copy(epochSeconds = now - secondsAgo),
                    hourly = air.hourly.map { it.copy(europeanAqi = 61) },
                ),
            )
            return map(forecast, evening).metrics.filterIsInstance<WeatherMetricItem.AirQuality>().single().europeanAqi
        }

        assertEquals(60, cardWhenMeasured(secondsAgo = 60L))
        assertEquals(61, cardWhenMeasured(secondsAgo = 3_600L))
    }

    @Test
    fun rangesUnderTheCardsIncludeTheValueOnTheCard() {
        val source = bucharestForecast()
        val current = requireNotNull(source.current).copy(visibilityMeters = 300.0)
        val card = map(source.copy(current = current), evening)
            .metrics.filterIsInstance<WeatherMetricItem.Visibility>().single()

        assertEquals(300.0, card.meters, 0.0)
        assertEquals(300.0, card.next24HoursMeters.first()!!, 0.0)
    }

    @Test
    fun sunCardKnowsBothTimesAndWhereTheSunIs() {
        val forecast = bucharestForecast()
        val midday = sun(forecast, LocalDateTime.of(2026, 12, 27, 12, 15))
        val night = sun(forecast, evening)

        assertTrue(midday.sunriseTime!! < midday.sunsetTime!!)
        assertEquals(midday.sunsetTime, night.sunsetTime)
        assertEquals(0.51f, midday.dayProgress, 0.01f)
        assertEquals(0.86f, night.dayProgress, 0.01f)
        assertTrue(altitudeNow(midday) > 0.0)
        assertTrue(altitudeNow(night) < 0.0)
    }

    private fun altitudeNow(sun: WeatherMetricItem.Sun): Double =
        sun.altitudesDegrees[(sun.dayProgress * (sun.altitudesDegrees.size - 1)).roundToInt()]

    @Test
    fun rainCardCountsOnlyTheHoursItShows() {
        val source = bucharestForecast()
        val now = evening.atZone(bucharestZone).toEpochSecond()
        val wetHour = source.hourly.first { it.epochSeconds > now }.epochSeconds
        val hours = source.hourly.map { hour ->
            // It poured in the morning, which is over, and one light shower is still to come.
            when {
                hour.epochSeconds < now - 3_600L -> hour.copy(precipitationMm = 4.0)
                hour.epochSeconds == wetHour -> hour.copy(precipitationMm = 0.6)
                else -> hour.copy(precipitationMm = 0.0)
            }
        }
        val rain = map(source.copy(hourly = hours), evening)
            .metrics.filterIsInstance<WeatherMetricItem.Precipitation>().single()

        assertEquals(0.6, rain.totalMm, 0.001)
        assertEquals(24, rain.hourlyMm.size)
        assertEquals(20, rain.firstHourOfDay)
        assertTrue(rain.isExpected)
    }

    @Test
    fun nowIsTheSameNumberEverywhereOnTheScreen() {
        val source = bucharestForecast()
        val current = requireNotNull(source.current).copy(temperatureC = 7.7, weatherCode = 61)
        val content = map(source.copy(current = current), evening)

        assertEquals(7.7, content.currentTemperatureC)
        assertEquals(7.7, content.hourly.first().temperatureC)
        assertEquals(61, content.hourly.first().weatherCode)
        assertEquals(listOf(7.7), content.daily.mapNotNull { it.currentTempC })
    }

    @Test
    fun wideCardsLeaveNoHolesAndQuietOnesComeLast() {
        val metrics = map(bucharestForecast(), evening).metrics
        val rain = metrics.filterIsInstance<WeatherMetricItem.Precipitation>().single()
        for (total in listOf(0.0, 3.2)) {
            for (uv in listOf(0.0, 6.0)) {
                val changed = metrics.map {
                    when (it) {
                        is WeatherMetricItem.Precipitation -> rain.copy(totalMm = total)
                        is WeatherMetricItem.Uv -> it.copy(index = uv, peakNext24Hours = uv)
                        else -> it
                    }
                }
                val rows = arrangeMetrics(changed, columns = 2)
                val isWideOnPurpose = { row: List<WeatherMetricItem> ->
                    row.single() is WeatherMetricItem.Sun || row.single() is WeatherMetricItem.Precipitation
                }
                val single = rows.filter { row -> row.size == 1 && !row.single().isQuiet }

                assertEquals(changed.toSet(), rows.flatten().toSet())
                assertEquals(changed.size, rows.flatten().size)
                assertTrue("rain $total, UV $uv: $single", single.all(isWideOnPurpose))
                assertEquals(rows.flatten().sortedBy { it.isQuiet }, rows.flatten())
            }
        }
    }

    @Test
    fun aSmallChanceIsShownOnlyNextToAWetIcon() {
        assertNull(shownChance(percent = 15, weatherCode = 3))
        assertEquals(15, shownChance(percent = 15, weatherCode = 61))
        assertEquals(20, shownChance(percent = 20, weatherCode = 3))
        assertNull(shownChance(percent = 0, weatherCode = 61))
        assertNull(shownChance(percent = null, weatherCode = 61))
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
        assertNull(card.sunsetTime)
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
