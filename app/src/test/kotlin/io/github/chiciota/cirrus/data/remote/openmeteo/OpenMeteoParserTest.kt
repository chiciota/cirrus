package io.github.chiciota.cirrus.data.remote.openmeteo

import io.github.chiciota.cirrus.domain.ForecastSupplementer
import io.github.chiciota.cirrus.domain.model.WeatherModel
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenMeteoParserTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    @Test
    fun parsesRealBucharestAutoFixture() {
        val response = decodeFixture<OpenMeteoForecastResponse>("forecast_bucharest_auto.json")
        val forecast = OpenMeteoMapper.toDomainForecast(
            response = response,
            placeId = 1L,
            model = WeatherModel.AUTO,
            fetchedAtEpochMillis = 123_456L,
        )

        assertEquals("Europe/Bucharest", forecast.timezone)
        assertEquals(7_200, forecast.utcOffsetSeconds)
        assertEquals(264, forecast.hourly.size)
        assertEquals(11, forecast.daily.size)
        assertEquals("2026-12-26", forecast.daily.first().dateIso)
        assertEquals("2027-01-05", forecast.daily.last().dateIso)

        val current = requireNotNull(forecast.current)
        assertEquals(3.4, current.temperatureC!!, 0.001)
        assertEquals(95, current.relativeHumidityPercent)
        assertEquals(false, current.isDay)
        assertEquals(45, current.weatherCode)
        assertNotNull(current.dewPointC)
        assertNotNull(current.visibilityMeters)
        assertNotNull(current.uvIndex)
        assertTrue(forecast.hourly.all { it.uvIndex != null && it.visibilityMeters != null })
        assertTrue(forecast.daily.all { it.uvIndexMax != null })
    }

    @Test
    fun parsesRealEcmwfFixtureWithNullUvAndSupplementsOnlyUvFromAuto() {
        val ecmwfDto = decodeFixture<OpenMeteoForecastResponse>("forecast_bucharest_ecmwf.json")
        val autoDto = decodeFixture<OpenMeteoForecastResponse>("forecast_bucharest_auto.json")

        val ecmwf = OpenMeteoMapper.toDomainForecast(
            response = ecmwfDto,
            placeId = 1L,
            model = WeatherModel.ECMWF,
            fetchedAtEpochMillis = 123_456L,
        )

        assertEquals(264, ecmwf.hourly.size)
        assertEquals(11, ecmwf.daily.size)
        assertTrue(ecmwf.hourly.all { it.uvIndex == null })
        assertTrue(ecmwf.daily.all { it.uvIndexMax == null })
        assertTrue(ecmwf.hourly.all { it.visibilityMeters != null })
        assertNull(ecmwf.current?.uvIndex)
        assertNotNull(ecmwf.current?.visibilityMeters)

        val merged = ForecastSupplementer.merge(
            primary = ecmwf,
            supplement = OpenMeteoMapper.toForecastSupplement(autoDto),
        )

        assertEquals(264, merged.hourly.size)
        assertEquals(11, merged.daily.size)
        assertTrue(merged.hourly.all { it.uvIndex != null })
        assertTrue(merged.daily.all { it.uvIndexMax != null })
        assertNotNull(merged.current?.uvIndex)

        // Temperature, precipitation, and visibility stay strictly ECMWF's own values.
        assertEquals(ecmwf.hourly.map { it.temperatureC }, merged.hourly.map { it.temperatureC })
        assertEquals(ecmwf.hourly.map { it.precipitationMm }, merged.hourly.map { it.precipitationMm })
        assertEquals(ecmwf.hourly.map { it.visibilityMeters }, merged.hourly.map { it.visibilityMeters })
        assertEquals(ecmwf.daily.map { it.temperatureMaxC }, merged.daily.map { it.temperatureMaxC })
        assertEquals(ecmwf.daily.map { it.precipitationSumMm }, merged.daily.map { it.precipitationSumMm })
    }

    @Test
    fun parsesRealIconFixtureDropsEmptyHorizonAndSupplementsOnlyExistingEntries() {
        val iconDto = decodeFixture<OpenMeteoForecastResponse>("forecast_bucharest_icon.json")
        val autoDto = decodeFixture<OpenMeteoForecastResponse>("forecast_bucharest_auto.json")

        val icon = OpenMeteoMapper.toDomainForecast(
            response = iconDto,
            placeId = 1L,
            model = WeatherModel.ICON,
            fetchedAtEpochMillis = 123_456L,
        )

        // ICON has ~7-9 days of data in the 11-day request; empty trailing days/hours must be dropped.
        assertEquals(219, icon.hourly.size)
        assertEquals(9, icon.daily.size)
        assertTrue(icon.hourly.all { it.uvIndex == null && it.visibilityMeters == null })
        assertTrue(icon.daily.all { it.uvIndexMax == null })

        val merged = ForecastSupplementer.merge(
            primary = icon,
            supplement = OpenMeteoMapper.toForecastSupplement(autoDto),
        )

        // Must NOT extend ICON's horizon with extra Auto days/hours.
        assertEquals(219, merged.hourly.size)
        assertEquals(9, merged.daily.size)
        assertTrue(merged.hourly.all { it.uvIndex != null && it.visibilityMeters != null })
        assertTrue(merged.daily.all { it.uvIndexMax != null })
        assertNotNull(merged.current?.uvIndex)
        assertNotNull(merged.current?.visibilityMeters)

        // Temperature and precipitation must never be mixed from Auto.
        assertEquals(icon.hourly.map { it.temperatureC }, merged.hourly.map { it.temperatureC })
        assertEquals(icon.hourly.map { it.precipitationMm }, merged.hourly.map { it.precipitationMm })
        assertEquals(icon.daily.map { it.temperatureMaxC }, merged.daily.map { it.temperatureMaxC })
        assertEquals(icon.daily.map { it.precipitationSumMm }, merged.daily.map { it.precipitationSumMm })
    }

    @Test
    fun parsesRealTokyoForeignTimezoneFixture() {
        val response = decodeFixture<OpenMeteoForecastResponse>("forecast_tokyo_auto.json")
        val forecast = OpenMeteoMapper.toDomainForecast(
            response = response,
            placeId = 2L,
            model = WeatherModel.AUTO,
            fetchedAtEpochMillis = 123_456L,
        )

        assertEquals("Asia/Tokyo", forecast.timezone)
        assertEquals(32_400, forecast.utcOffsetSeconds)
        assertEquals("2026-12-27", forecast.daily.first().dateIso)
        assertEquals("2027-01-06", forecast.daily.last().dateIso)

        val zone = OpenMeteoTimeParser.resolveZoneId(forecast.timezone, forecast.utcOffsetSeconds)
        assertEquals(ZoneId.of("Asia/Tokyo"), zone)

        val currentZoned = Instant.ofEpochSecond(forecast.current!!.epochSeconds).atZone(zone)
        assertEquals(2026, currentZoned.year)
        assertEquals(12, currentZoned.monthValue)
        assertEquals(28, currentZoned.dayOfMonth)
        assertEquals(3, currentZoned.hour)
        assertEquals(45, currentZoned.minute)
    }

    @Test
    fun parsesRealFallBackDstTransitionMonotonically() {
        val response = decodeFixture<OpenMeteoForecastResponse>("forecast_bucharest_dst_fallback.json")
        val forecast = OpenMeteoMapper.toDomainForecast(
            response = response,
            placeId = 1L,
            model = WeatherModel.AUTO,
            fetchedAtEpochMillis = 123_456L,
        )

        assertEquals("Europe/Bucharest", forecast.timezone)
        assertEquals(72, forecast.hourly.size)

        // Every consecutive hour must advance by exactly 3600 UTC seconds.
        for (i in 1 until forecast.hourly.size) {
            val delta = forecast.hourly[i].epochSeconds - forecast.hourly[i - 1].epochSeconds
            assertEquals("Hour gap at index $i", 3_600L, delta)
        }

        // In Europe/Bucharest on 2026-10-25, 03:00 occurs twice: once at +03:00 and once at +02:00.
        val zone = OpenMeteoTimeParser.resolveZoneId(forecast.timezone, forecast.utcOffsetSeconds)
        val threeAmOnDstDay = forecast.hourly
            .map { Instant.ofEpochSecond(it.epochSeconds).atZone(zone) }
            .filter { it.year == 2026 && it.monthValue == 10 && it.dayOfMonth == 25 && it.hour == 3 }

        assertEquals(2, threeAmOnDstDay.size)
        assertEquals("+03:00", threeAmOnDstDay[0].offset.id)
        assertEquals("+02:00", threeAmOnDstDay[1].offset.id)
    }

    @Test
    fun parsesSpringForwardDstTransitionWithoutTimestampCollision() {
        val springResponse = OpenMeteoForecastResponse(
            timezone = "Europe/Bucharest",
            utcOffsetSeconds = 7_200,
            hourly = OpenMeteoHourlyDto(
                time = listOf(
                    "2026-03-29T01:00",
                    "2026-03-29T02:00",
                    "2026-03-29T03:00",
                    "2026-03-29T04:00",
                ),
                temperature2m = listOf(6.0, 5.5, 5.0, 5.2),
            ),
        )

        val forecast = OpenMeteoMapper.toDomainForecast(
            response = springResponse,
            placeId = 1L,
            model = WeatherModel.AUTO,
            fetchedAtEpochMillis = 123_456L,
        )

        assertEquals(4, forecast.hourly.size)
        for (i in 1 until forecast.hourly.size) {
            assertEquals(
                3_600L,
                forecast.hourly[i].epochSeconds - forecast.hourly[i - 1].epochSeconds,
            )
        }

        val zone = OpenMeteoTimeParser.resolveZoneId(forecast.timezone, forecast.utcOffsetSeconds)
        val localHours = forecast.hourly.map {
            val z = Instant.ofEpochSecond(it.epochSeconds).atZone(zone)
            "${z.hour}${z.offset.id}"
        }
        assertEquals(listOf("1+02:00", "2+02:00", "4+03:00", "5+03:00"), localHours)
    }

    @Test
    fun parsesRealAirQualityFixturesPreservingNullPollenOutsideEurope() {
        val bucharestAq = OpenMeteoMapper.toDomainAirQuality(
            decodeFixture("air_quality_bucharest.json"),
        )
        assertNotNull(bucharestAq)
        assertEquals(57, bucharestAq!!.current?.europeanAqi)
        assertEquals(79, bucharestAq.current?.usAqi)
        assertTrue(bucharestAq.current!!.pollen.hasAnyData())
        assertEquals(72, bucharestAq.hourly.size)

        val tokyoAq = OpenMeteoMapper.toDomainAirQuality(
            decodeFixture("air_quality_tokyo.json"),
        )
        assertNotNull(tokyoAq)
        assertEquals(65, tokyoAq!!.current?.europeanAqi)
        assertEquals(130, tokyoAq.current?.usAqi)
        assertFalse(tokyoAq.current!!.pollen.hasAnyData())
        assertNull(tokyoAq.current!!.pollen.birch)
        assertNull(tokyoAq.current!!.pollen.ragweed)
    }

    @Test
    fun parsesRealGeocodingFixturesIncludingEmptyResult() {
        val results = OpenMeteoMapper.toDomainGeocodingPlaces(
            decodeFixture("geocoding_bucharest.json"),
        )
        assertEquals(3, results.size)
        assertEquals("Bucharest", results.first().name)
        assertEquals("RO", results.first().countryCode)
        assertEquals("Romania", results.first().country)
        assertEquals("Europe/Bucharest", results.first().timezone)
        assertNull(results[1].population)

        val empty = OpenMeteoMapper.toDomainGeocodingPlaces(
            decodeFixture("geocoding_empty.json"),
        )
        assertTrue(empty.isEmpty())
    }

    @Test
    fun handlesNullFieldsShortArraysAndInvalidTimestampsGracefully() {
        val malformed = OpenMeteoForecastResponse(
            timezone = "Invalid/Zone",
            utcOffsetSeconds = 3_600,
            current = OpenMeteoCurrentDto(
                time = "2026-12-27T10:00",
                temperature2m = null,
                weatherCode = null,
            ),
            hourly = OpenMeteoHourlyDto(
                time = listOf("not-a-date", "2026-12-27T10:00", "2026-12-27T11:00"),
                temperature2m = listOf(1.0, 2.5), // shorter than time list; index 2 missing
                isDay = listOf(1, 1, 1), // index 2 has only is_day -> dropped
            ),
            daily = OpenMeteoDailyDto(
                time = listOf("", "2026-12-27", "2026-12-28"),
                temperature2mMax = listOf(10.0, null, null),
                temperature2mMin = listOf(2.0, -1.0), // index 2 has no weather data -> dropped
                sunrise = listOf(null, "invalid-sunrise", "2026-12-28T07:50"),
            ),
        )

        val forecast = OpenMeteoMapper.toDomainForecast(
            response = malformed,
            placeId = 9L,
            model = WeatherModel.AUTO,
            fetchedAtEpochMillis = 500L,
        )

        // Falls back to fixed offset when IANA timezone is invalid.
        assertEquals("+01:00", OpenMeteoTimeParser.resolveZoneId(forecast.timezone, forecast.utcOffsetSeconds).id)
        assertNull(forecast.current?.temperatureC)
        assertEquals(1, forecast.hourly.size)
        assertEquals(2.5, forecast.hourly.first().temperatureC!!, 0.0)
        assertEquals(1, forecast.daily.size)
        assertEquals("2026-12-27", forecast.daily.first().dateIso)
        assertNull(forecast.daily.first().temperatureMaxC)
        assertEquals(-1.0, forecast.daily.first().temperatureMinC!!, 0.0)
        assertNull(forecast.daily.first().sunriseEpochSeconds)
    }

    private inline fun <reified T> decodeFixture(fileName: String): T {
        val raw = requireNotNull(
            javaClass.classLoader?.getResourceAsStream("fixtures/$fileName"),
        ) { "Missing test fixture fixtures/$fileName" }
            .bufferedReader()
            .use { it.readText() }
        return json.decodeFromString(raw)
    }
}
