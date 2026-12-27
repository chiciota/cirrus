package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.TimeOfDayBucket
import io.github.chiciota.cirrus.domain.model.WeatherVisualGroup
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherAtmosphereClassifierTest {

    private val bucharest = ZoneId.of("Europe/Bucharest")

    @Test
    fun classifiesAllFiveWeatherGroupsFromWmoCodes() {
        assertEquals(WeatherVisualGroup.CLEAR, WeatherAtmosphereClassifier.classifyWeatherCode(0))
        assertEquals(WeatherVisualGroup.CLEAR, WeatherAtmosphereClassifier.classifyWeatherCode(1))
        assertEquals(WeatherVisualGroup.CLOUDY, WeatherAtmosphereClassifier.classifyWeatherCode(2))
        assertEquals(WeatherVisualGroup.CLOUDY, WeatherAtmosphereClassifier.classifyWeatherCode(3))
        assertEquals(WeatherVisualGroup.FOG, WeatherAtmosphereClassifier.classifyWeatherCode(45))
        assertEquals(WeatherVisualGroup.FOG, WeatherAtmosphereClassifier.classifyWeatherCode(48))
        assertEquals(WeatherVisualGroup.PRECIPITATION, WeatherAtmosphereClassifier.classifyWeatherCode(61))
        assertEquals(WeatherVisualGroup.PRECIPITATION, WeatherAtmosphereClassifier.classifyWeatherCode(73))
        assertEquals(WeatherVisualGroup.STORM, WeatherAtmosphereClassifier.classifyWeatherCode(95))
        assertEquals(WeatherVisualGroup.STORM, WeatherAtmosphereClassifier.classifyWeatherCode(99))
        assertEquals(WeatherVisualGroup.CLOUDY, WeatherAtmosphereClassifier.classifyWeatherCode(null))
    }

    @Test
    fun classifiesFourTimesOfDayUsingSunriseAndSunset() {
        val sunrise = epoch(2026, 6, 15, 5, 30)
        val sunset = epoch(2026, 6, 15, 21, 0)

        assertEquals(
            TimeOfDayBucket.DAWN,
            WeatherAtmosphereClassifier.classifyTimeOfDay(
                nowEpochSeconds = epoch(2026, 6, 15, 5, 45),
                sunriseEpochSeconds = sunrise,
                sunsetEpochSeconds = sunset,
                timezone = "Europe/Bucharest",
                utcOffsetSeconds = 10_800,
            ),
        )
        assertEquals(
            TimeOfDayBucket.DAY,
            WeatherAtmosphereClassifier.classifyTimeOfDay(
                nowEpochSeconds = epoch(2026, 6, 15, 13, 0),
                sunriseEpochSeconds = sunrise,
                sunsetEpochSeconds = sunset,
                timezone = "Europe/Bucharest",
                utcOffsetSeconds = 10_800,
            ),
        )
        assertEquals(
            TimeOfDayBucket.DUSK,
            WeatherAtmosphereClassifier.classifyTimeOfDay(
                nowEpochSeconds = epoch(2026, 6, 15, 20, 30),
                sunriseEpochSeconds = sunrise,
                sunsetEpochSeconds = sunset,
                timezone = "Europe/Bucharest",
                utcOffsetSeconds = 10_800,
            ),
        )
        assertEquals(
            TimeOfDayBucket.NIGHT,
            WeatherAtmosphereClassifier.classifyTimeOfDay(
                nowEpochSeconds = epoch(2026, 6, 15, 23, 0),
                sunriseEpochSeconds = sunrise,
                sunsetEpochSeconds = sunset,
                timezone = "Europe/Bucharest",
                utcOffsetSeconds = 10_800,
            ),
        )
    }

    @Test
    fun fallsBackToLocalHourInCityTimezoneWhenSunTimesAreMissing() {
        val tokyo = ZoneId.of("Asia/Tokyo")
        val dawn = ZonedDateTime.of(2026, 12, 27, 6, 15, 0, 0, tokyo).toEpochSecond()
        val night = ZonedDateTime.of(2026, 12, 27, 23, 30, 0, 0, tokyo).toEpochSecond()

        assertEquals(
            TimeOfDayBucket.DAWN,
            WeatherAtmosphereClassifier.classifyTimeOfDay(
                nowEpochSeconds = dawn,
                sunriseEpochSeconds = null,
                sunsetEpochSeconds = null,
                timezone = "Asia/Tokyo",
                utcOffsetSeconds = 32_400,
            ),
        )
        assertEquals(
            TimeOfDayBucket.NIGHT,
            WeatherAtmosphereClassifier.classifyTimeOfDay(
                nowEpochSeconds = night,
                sunriseEpochSeconds = null,
                sunsetEpochSeconds = null,
                timezone = "Asia/Tokyo",
                utcOffsetSeconds = 32_400,
            ),
        )
    }

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, bucharest).toEpochSecond()
}
