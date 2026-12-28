package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.DailyWeather
import io.github.chiciota.cirrus.domain.model.LunarPhase
import io.github.chiciota.cirrus.domain.model.SunDay
import java.time.OffsetDateTime
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reference values: US Naval Observatory data services, Bucharest, 2026-12-28 (UTC+2). */
class AstronomyCalculatorTest {

    private val latitude = 44.43
    private val longitude = 26.10
    private val noon = epoch("2026-12-28T12:00:00+02:00")

    @Test
    fun moonPhaseAndIlluminationMatchUsno() {
        val moon = AstronomyCalculator.moonInfo(latitude, longitude, noon)

        assertEquals(LunarPhase.WANING_GIBBOUS, moon.phase)
        assertEquals(0.75, moon.illuminatedFraction, 0.03)
        assertTrue("waning moon is past 180 degrees", moon.phaseAngleDegrees in 180.0..270.0)
    }

    @Test
    fun moonRiseAndSetMatchUsnoWithinTwoMinutes() {
        val midnight = epoch("2026-12-28T00:00:00+02:00")
        val moon = AstronomyCalculator.moonInfo(latitude, longitude, midnight)

        assertWithin("moonset", epoch("2026-12-28T10:49:00+02:00"), moon.nextSetEpochSeconds, minutes = 2)
        assertWithin("moonrise", epoch("2026-12-28T22:22:00+02:00"), moon.nextRiseEpochSeconds, minutes = 2)
    }

    @Test
    fun nextPrincipalPhasesMatchUsno() {
        val moon = AstronomyCalculator.moonInfo(latitude, longitude, noon)

        assertWithin("new moon", epoch("2027-01-07T20:24:00Z"), moon.nextNewMoonEpochSeconds, minutes = 15)
        assertWithin("full moon", epoch("2027-01-22T12:17:00Z"), moon.nextFullMoonEpochSeconds, minutes = 15)
    }

    /** USNO defines sunrise and sunset as the sun's centre being 50 arcminutes below the horizon. */
    @Test
    fun sunAltitudeMatchesUsnoSunriseAndSunset() {
        val sunrise = epoch("2026-12-28T07:51:00+02:00")
        val sunset = epoch("2026-12-28T16:43:00+02:00")

        assertEquals(-50.0 / 60.0, AstronomyCalculator.sunAltitudeDegrees(latitude, longitude, sunrise), 0.2)
        assertEquals(-50.0 / 60.0, AstronomyCalculator.sunAltitudeDegrees(latitude, longitude, sunset), 0.2)
        assertTrue(AstronomyCalculator.sunAltitudeDegrees(latitude, longitude, noon) > 20.0)
    }

    @Test
    fun recognizesOpenMeteoPolarNightAndPolarDay() {
        val midnight = epoch("2026-12-28T00:00:00+01:00")

        assertEquals(SunDay.PolarNight, AstronomyCalculator.sunDay(day(midnight, midnight)))
        assertEquals(SunDay.PolarDay, AstronomyCalculator.sunDay(day(midnight, midnight + 86_400L)))
        assertNull(AstronomyCalculator.sunDay(day(null, midnight)))

        val regular = AstronomyCalculator.sunDay(day(midnight + 28_260L, midnight + 60_180L))
        assertEquals(532.0, (regular as SunDay.Regular).daylightMinutes, 0.0)
    }

    private fun assertWithin(label: String, expected: Long, actual: Long?, minutes: Long) {
        requireNotNull(actual) { "$label missing" }
        val difference = abs(actual - expected)
        assertTrue("$label differs by $difference s", difference <= minutes * 60)
    }

    private fun epoch(iso: String): Long = OffsetDateTime.parse(iso).toEpochSecond()

    private fun day(sunrise: Long?, sunset: Long?) = DailyWeather(
        dateIso = "2026-12-28",
        weatherCode = null,
        temperatureMaxC = null,
        temperatureMinC = null,
        sunriseEpochSeconds = sunrise,
        sunsetEpochSeconds = sunset,
        uvIndexMax = null,
        precipitationSumMm = null,
        precipitationProbabilityMaxPercent = null,
        windSpeedMaxKmh = null,
        windGustsMaxKmh = null,
    )
}
