package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.BackgroundSettings
import io.github.chiciota.cirrus.domain.model.FrostThreshold
import io.github.chiciota.cirrus.domain.model.HourlyWeather
import io.github.chiciota.cirrus.domain.model.PrecipitationType
import io.github.chiciota.cirrus.domain.model.RainThreshold
import io.github.chiciota.cirrus.domain.model.ThresholdEvent
import io.github.chiciota.cirrus.domain.model.ThresholdKind
import io.github.chiciota.cirrus.domain.model.WindThreshold
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThresholdRulesTest {

    /** Hour 0 of the test timeline; "now" is 10 minutes later unless stated otherwise. */
    private val start = 1_798_437_600L
    private val now = start + 600L

    @Test
    fun nothingIsReportedWhileEveryAlertIsOff() {
        val storm = hours(24) { copy(precipitationMm = 9.0, precipitationProbabilityPercent = 100, temperatureC = -20.0, windGustsKmh = 120.0) }

        assertTrue(ThresholdRules.detect(storm, BackgroundSettings(), now).isEmpty())
    }

    @Test
    fun rainNeedsBothTheAmountAndTheProbability() {
        val unlikely = hours(24) { if (it == 5) rain(3.0, 49) else this }
        val drizzle = hours(24) { if (it == 5) rain(0.1, 90) else this }
        val exact = hours(24) { if (it == 5) rain(0.2, 50) else this }

        assertNull(rain(unlikely))
        assertNull(rain(drizzle))
        assertEquals(at(5) to at(6), rain(exact)?.interval())
    }

    @Test
    fun chosenLimitDecidesWhichHoursCount() {
        val day = hours(24) {
            when (it) {
                3 -> rain(0.4, 80)
                4 -> rain(2.6, 90)
                else -> this
            }
        }

        assertEquals(at(3), rain(day)?.startEpochSeconds)
        assertEquals(at(4), rain(day, RainThreshold.MODERATE)?.startEpochSeconds)
        assertNull(rain(day, RainThreshold.HEAVY))
    }

    @Test
    fun showersWithShortBreaksAreOneEventAndLongBreaksAreNot() {
        val shortBreak = hours(24) { if (it in listOf(2, 6)) rain(1.0, 70) else this }
        val longBreak = hours(24) { if (it in listOf(2, 7)) rain(1.0, 70) else this }

        assertEquals(at(2) to at(7), rain(shortBreak)?.interval())
        assertEquals(at(2) to at(3), rain(longBreak)?.interval())
    }

    @Test
    fun rainEventReportsItsPeakAndItsMostDangerousForm() {
        val day = hours(24) {
            when (it) {
                4 -> rain(0.5, 60).copy(weatherCode = 73)
                5 -> rain(1.4, 85).copy(weatherCode = 66)
                6 -> rain(0.7, 95).copy(weatherCode = 61)
                else -> this
            }
        }
        val event = requireNotNull(rain(day))

        assertEquals(1.4, event.peak, 0.0)
        assertEquals(95, event.maxProbabilityPercent)
        assertEquals(PrecipitationType.FREEZING_RAIN, event.precipitationType)
    }

    @Test
    fun nightFrostIsFoundInTheEveningWithItsLowestTemperature() {
        val night = hours(24) { copy(temperatureC = if (it in 6..11) -(it - 5.0) else 4.0) }
        val event = requireNotNull(detect(night, BackgroundSettings(isFrostAlertOn = true)))

        assertEquals(at(6) to at(12), event.interval())
        assertEquals(-6.0, event.peak, 0.0)
        assertNull(detect(night, BackgroundSettings(isFrostAlertOn = true, frostThreshold = FrostThreshold.SEVERE)))
    }

    @Test
    fun windComparesGustsAndUsesTheMeanSpeedOnlyWhenGustsAreMissing() {
        val on = BackgroundSettings(isWindAlertOn = true, windThreshold = WindThreshold.STRONG)
        val gusty = hours(24) { copy(windSpeedKmh = 20.0, windGustsKmh = if (it == 3) 55.0 else 30.0) }
        val calmGusts = hours(24) { copy(windSpeedKmh = 60.0, windGustsKmh = 50.0) }
        val noGusts = hours(24) { copy(windSpeedKmh = if (it == 3) 61.0 else 10.0) }

        assertEquals(55.0, detect(gusty, on)?.peak)
        assertNull(detect(calmGusts, on))
        assertEquals(61.0, detect(noGusts, on)?.peak)
    }

    @Test
    fun onlyEventsStartingInTheNextTwelveHoursCount() {
        val inside = hours(48) { if (it in 12..20) rain(1.0, 70) else this }
        val outside = hours(48) { if (it in 13..20) rain(1.0, 70) else this }

        assertEquals("the end may lie further away", at(21), rain(inside)?.endEpochSeconds)
        assertNull(rain(outside))
    }

    @Test
    fun eventInProgressIsReportedUnlessItIsAlmostOver() {
        val raining = hours(24) { if (it in 0..1) rain(1.0, 70) else this }

        assertTrue(requireNotNull(rain(raining)).isInProgress(now))
        assertNull(rain(raining, now = at(1) + 31 * 60L))

        val nextShower = hours(24) { if (it in listOf(0, 9)) rain(1.0, 70) else this }
        val later = requireNotNull(rain(nextShower, now = at(0) + 45 * 60L))
        assertEquals(at(9), later.startEpochSeconds)
        assertFalse(later.isInProgress(now))
    }

    @Test
    fun missingValuesNeverTriggerAnAlert() {
        val all = BackgroundSettings(isRainAlertOn = true, isFrostAlertOn = true, isWindAlertOn = true)

        assertTrue(ThresholdRules.detect(hours(24) { this }, all, now).isEmpty())
        assertTrue(ThresholdRules.detect(emptyList(), all, now).isEmpty())
    }

    private fun rain(
        hourly: List<HourlyWeather>,
        threshold: RainThreshold = RainThreshold.ANY,
        now: Long = this.now,
    ): ThresholdEvent? = ThresholdRules
        .detect(hourly, BackgroundSettings(isRainAlertOn = true, rainThreshold = threshold), now)
        .singleOrNull()
        ?.also { assertEquals(ThresholdKind.RAIN, it.kind) }

    private fun detect(hourly: List<HourlyWeather>, settings: BackgroundSettings): ThresholdEvent? =
        ThresholdRules.detect(hourly, settings, now).singleOrNull()

    private fun at(hour: Int): Long = start + hour * 3_600L

    private fun ThresholdEvent.interval() = startEpochSeconds to endEpochSeconds

    private fun HourlyWeather.rain(mm: Double, probability: Int) =
        copy(precipitationMm = mm, precipitationProbabilityPercent = probability)

    private fun hours(count: Int, change: HourlyWeather.(Int) -> HourlyWeather): List<HourlyWeather> =
        List(count) { index ->
            HourlyWeather(
                epochSeconds = at(index),
                temperatureC = null,
                relativeHumidityPercent = null,
                dewPointC = null,
                apparentTemperatureC = null,
                precipitationProbabilityPercent = null,
                precipitationMm = null,
                weatherCode = null,
                pressureMslHpa = null,
                visibilityMeters = null,
                windSpeedKmh = null,
                windDirectionDegrees = null,
                windGustsKmh = null,
                uvIndex = null,
                isDay = null,
            ).change(index)
        }
}
