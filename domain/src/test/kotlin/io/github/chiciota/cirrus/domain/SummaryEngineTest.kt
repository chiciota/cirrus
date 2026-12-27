package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.ComparisonReference
import io.github.chiciota.cirrus.domain.model.CurrentWeather
import io.github.chiciota.cirrus.domain.model.DailyWeather
import io.github.chiciota.cirrus.domain.model.HourlyWeather
import io.github.chiciota.cirrus.domain.model.PrecipitationTiming
import io.github.chiciota.cirrus.domain.model.SummaryEvent
import io.github.chiciota.cirrus.domain.model.TemperatureComparison
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.model.WeatherModel
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class SummaryEngineTest {

    private val bucharestZone = ZoneId.of("Europe/Bucharest")

    @Test
    fun fourDegreesColderThanYesterdayAndRainAfter17() {
        val now = localEpoch(2026, 6, 15, 7, 30)
        val forecast = buildForecast(
            yesterdayMax = 24.0,
            todayMax = 20.0,
            tomorrowMax = 22.0,
            hourlyOverrides = mapOf(
                17 to dryHour(localEpoch(2026, 6, 15, 17, 0)).copy(
                    weatherCode = 61,
                    precipitationMm = 1.2,
                    precipitationProbabilityPercent = 75,
                ),
            ),
        )

        val summary = SummaryEngine.generate(forecast, now)

        assertEquals(
            TemperatureComparison.Colder(4.0, ComparisonReference.TODAY_VS_YESTERDAY),
            summary.comparison,
        )
        assertEquals(
            SummaryEvent.Rain(PrecipitationTiming.StartsAfter(17)),
            summary.event,
        )
    }

    @Test
    fun differenceBelowTwoDegreesReportsSimilar() {
        val now = localEpoch(2026, 6, 15, 8, 0)
        val slightlyWarmer = buildForecast(yesterdayMax = 20.0, todayMax = 21.9, tomorrowMax = 22.0)
        val slightlyColder = buildForecast(yesterdayMax = 20.0, todayMax = 18.1, tomorrowMax = 22.0)

        assertEquals(
            TemperatureComparison.Similar(ComparisonReference.TODAY_VS_YESTERDAY),
            SummaryEngine.generate(slightlyWarmer, now).comparison,
        )
        assertEquals(
            TemperatureComparison.Similar(ComparisonReference.TODAY_VS_YESTERDAY),
            SummaryEngine.generate(slightlyColder, now).comparison,
        )
    }

    @Test
    fun switchesToTomorrowVsTodayAtEighteenHundredLocalTime() {
        val forecast = buildForecast(yesterdayMax = 20.0, todayMax = 25.0, tomorrowMax = 19.0)

        val beforeSwitch = SummaryEngine.generate(forecast, localEpoch(2026, 6, 15, 17, 59))
        assertEquals(
            TemperatureComparison.Warmer(5.0, ComparisonReference.TODAY_VS_YESTERDAY),
            beforeSwitch.comparison,
        )

        val atSwitch = SummaryEngine.generate(forecast, localEpoch(2026, 6, 15, 18, 0))
        assertEquals(
            TemperatureComparison.Colder(6.0, ComparisonReference.TOMORROW_VS_TODAY),
            atSwitch.comparison,
        )
    }

    @Test
    fun rainThresholdsRequireBothFiftyPercentAndZeroPointTwoMm() {
        val now = localEpoch(2026, 6, 15, 7, 0)

        val lowProb = buildForecast(
            yesterdayMax = 20.0,
            todayMax = 20.0,
            tomorrowMax = 20.0,
            hourlyOverrides = mapOf(
                14 to dryHour(localEpoch(2026, 6, 15, 14, 0)).copy(
                    weatherCode = 61,
                    precipitationMm = 2.0,
                    precipitationProbabilityPercent = 49,
                ),
            ),
        )
        assertEquals(SummaryEvent.None, SummaryEngine.generate(lowProb, now).event)

        val lowAmount = buildForecast(
            yesterdayMax = 20.0,
            todayMax = 20.0,
            tomorrowMax = 20.0,
            hourlyOverrides = mapOf(
                14 to dryHour(localEpoch(2026, 6, 15, 14, 0)).copy(
                    weatherCode = 51,
                    precipitationMm = 0.19,
                    precipitationProbabilityPercent = 90,
                ),
            ),
        )
        assertEquals(SummaryEvent.None, SummaryEngine.generate(lowAmount, now).event)

        val exactThreshold = buildForecast(
            yesterdayMax = 20.0,
            todayMax = 20.0,
            tomorrowMax = 20.0,
            hourlyOverrides = mapOf(
                14 to dryHour(localEpoch(2026, 6, 15, 14, 0)).copy(
                    weatherCode = 61,
                    precipitationMm = 0.2,
                    precipitationProbabilityPercent = 50,
                ),
            ),
        )
        assertEquals(
            SummaryEvent.Rain(PrecipitationTiming.StartsAfter(14)),
            SummaryEngine.generate(exactThreshold, now).event,
        )
    }

    @Test
    fun ongoingRainReportsStopHourOrContinues() {
        val now = localEpoch(2026, 6, 15, 8, 25)

        val stopsAt11 = buildForecast(
            yesterdayMax = 20.0,
            todayMax = 18.0,
            tomorrowMax = 19.0,
            current = currentWeather(now, weatherCode = 61, precipMm = 0.8),
            hourlyOverrides = mapOf(
                8 to rainHour(localEpoch(2026, 6, 15, 8, 0)),
                9 to rainHour(localEpoch(2026, 6, 15, 9, 0)),
                10 to rainHour(localEpoch(2026, 6, 15, 10, 0)),
            ),
        )
        assertEquals(
            SummaryEvent.Rain(PrecipitationTiming.StopsAt(11)),
            SummaryEngine.generate(stopsAt11, now).event,
        )

        val allRain = (8..26).associateWith { offset ->
            val epoch = localEpoch(2026, 6, 15, 0, 0) + offset * 3_600L
            rainHour(epoch)
        }
        val continues = buildForecast(
            yesterdayMax = 20.0,
            todayMax = 18.0,
            tomorrowMax = 19.0,
            current = currentWeather(now, weatherCode = 63, precipMm = 1.5),
            hourlyOverrides = allRain,
        )
        assertEquals(
            SummaryEvent.Rain(PrecipitationTiming.Continues),
            SummaryEngine.generate(continues, now).event,
        )
    }

    @Test
    fun enforcesStrictEightLevelEventPriorityOrder() {
        val now = localEpoch(2026, 6, 15, 7, 0)

        // All lower events earlier, thunderstorm later -> thunderstorm wins
        val stormForecast = buildForecast(
            yesterdayMax = 20.0,
            todayMax = 20.0,
            tomorrowMax = 20.0,
            hourlyOverrides = mapOf(
                9 to dryHour(localEpoch(2026, 6, 15, 9, 0)).copy(uvIndex = 8.0),
                10 to dryHour(localEpoch(2026, 6, 15, 10, 0)).copy(temperatureC = -1.0),
                11 to dryHour(localEpoch(2026, 6, 15, 11, 0)).copy(weatherCode = 45),
                12 to dryHour(localEpoch(2026, 6, 15, 12, 0)).copy(windGustsKmh = 65.0),
                13 to rainHour(localEpoch(2026, 6, 15, 13, 0)),
                14 to dryHour(localEpoch(2026, 6, 15, 14, 0)).copy(weatherCode = 73, precipitationMm = 1.0, precipitationProbabilityPercent = 80),
                15 to dryHour(localEpoch(2026, 6, 15, 15, 0)).copy(weatherCode = 66),
                16 to dryHour(localEpoch(2026, 6, 15, 16, 0)).copy(weatherCode = 95),
            ),
        )
        assertEquals(SummaryEvent.Thunderstorm(16), SummaryEngine.generate(stormForecast, now).event)

        // Without thunderstorm -> freezing rain beats snow/rain/wind/fog/frost/UV
        val freezingForecast = stormForecast.copy(
            hourly = stormForecast.hourly.map {
                if (it.weatherCode == 95) it.copy(weatherCode = 3) else it
            },
        )
        assertEquals(SummaryEvent.FreezingRain(15), SummaryEngine.generate(freezingForecast, now).event)

        // Without freezing rain -> snow beats rain/wind/fog/frost/UV
        val snowForecast = freezingForecast.copy(
            hourly = freezingForecast.hourly.map {
                if (it.weatherCode == 66) it.copy(weatherCode = 3) else it
            },
        )
        assertEquals(
            SummaryEvent.Snow(PrecipitationTiming.StartsAfter(14)),
            SummaryEngine.generate(snowForecast, now).event,
        )

        // Without snow -> rain beats wind/fog/frost/UV
        val rainForecast = snowForecast.copy(
            hourly = snowForecast.hourly.map {
                if (it.weatherCode == 73) it.copy(weatherCode = 3, precipitationMm = 0.0, precipitationProbabilityPercent = 10) else it
            },
        )
        assertEquals(
            SummaryEvent.Rain(PrecipitationTiming.StartsAfter(13)),
            SummaryEngine.generate(rainForecast, now).event,
        )

        // Without rain -> wind beats fog/frost/UV
        val windForecast = rainForecast.copy(
            hourly = rainForecast.hourly.map {
                if (it.weatherCode == 61) it.copy(weatherCode = 3, precipitationMm = 0.0, precipitationProbabilityPercent = 10) else it
            },
        )
        assertEquals(SummaryEvent.StrongWind(12), SummaryEngine.generate(windForecast, now).event)

        // Without wind -> fog beats frost/UV
        val fogForecast = windForecast.copy(
            hourly = windForecast.hourly.map { it.copy(windGustsKmh = 15.0, windSpeedKmh = 10.0) },
        )
        assertEquals(SummaryEvent.Fog(11), SummaryEngine.generate(fogForecast, now).event)

        // Without fog -> frost beats UV
        val frostForecast = fogForecast.copy(
            hourly = fogForecast.hourly.map { if (it.weatherCode == 45) it.copy(weatherCode = 3) else it },
        )
        assertEquals(SummaryEvent.Frost(10), SummaryEngine.generate(frostForecast, now).event)

        // Without frost -> high UV wins
        val uvForecast = frostForecast.copy(
            hourly = frostForecast.hourly.map { it.copy(temperatureC = 18.0) },
        )
        assertEquals(SummaryEvent.HighUv(9), SummaryEngine.generate(uvForecast, now).event)
    }

    @Test
    fun ignoresEventsOutsideEighteenHourWindow() {
        val now = localEpoch(2026, 6, 15, 7, 0)
        val rainAtPlus18h = localEpoch(2026, 6, 16, 1, 0) // exactly +18h (outside [0, +18h))
        val forecast = buildForecast(
            yesterdayMax = 20.0,
            todayMax = 20.0,
            tomorrowMax = 20.0,
            hourlyOverrides = mapOf(25 to rainHour(rainAtPlus18h)),
        )

        assertEquals(SummaryEvent.None, SummaryEngine.generate(forecast, now).event)
    }

    @Test
    fun usesCityLocalTimezoneForEveningSwitchAndHourCalculation() {
        val tokyoZone = ZoneId.of("Asia/Tokyo")
        val now = ZonedDateTime.of(2026, 12, 27, 19, 15, 0, 0, tokyoZone).toEpochSecond()
        val rainEpoch = ZonedDateTime.of(2026, 12, 28, 2, 0, 0, 0, tokyoZone).toEpochSecond()

        val forecast = WeatherForecast(
            placeId = 2L,
            model = WeatherModel.AUTO,
            fetchedAtEpochMillis = 0L,
            timezone = "Asia/Tokyo",
            utcOffsetSeconds = 32_400,
            current = null,
            hourly = listOf(rainHour(rainEpoch)),
            daily = listOf(
                daily("2026-12-26", max = 14.0),
                daily("2026-12-27", max = 10.0),
                daily("2026-12-28", max = 13.0),
            ),
        )

        val summary = SummaryEngine.generate(forecast, now)
        assertEquals(
            TemperatureComparison.Warmer(3.0, ComparisonReference.TOMORROW_VS_TODAY),
            summary.comparison,
        )
        assertEquals(
            SummaryEvent.Rain(PrecipitationTiming.StartsAfter(2)),
            summary.event,
        )
    }

    @Test
    fun handlesNullAndMissingDailyDataGracefully() {
        val now = localEpoch(2026, 6, 15, 9, 0)
        val emptyForecast = WeatherForecast(
            placeId = 1L,
            model = WeatherModel.AUTO,
            fetchedAtEpochMillis = 0L,
            timezone = "Europe/Bucharest",
            utcOffsetSeconds = 10_800,
            current = null,
            hourly = emptyList(),
            daily = emptyList(),
        )

        val summary = SummaryEngine.generate(emptyForecast, now)
        assertEquals(TemperatureComparison.Unavailable, summary.comparison)
        assertEquals(SummaryEvent.None, summary.event)
    }

    private fun localEpoch(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, bucharestZone).toEpochSecond()

    private fun buildForecast(
        yesterdayMax: Double?,
        todayMax: Double?,
        tomorrowMax: Double?,
        current: CurrentWeather? = null,
        hourlyOverrides: Map<Int, HourlyWeather> = emptyMap(),
    ): WeatherForecast {
        val dayStart = localEpoch(2026, 6, 15, 0, 0)
        val hours = (0..35).map { offset ->
            hourlyOverrides[offset] ?: dryHour(dayStart + offset * 3_600L)
        }
        return WeatherForecast(
            placeId = 1L,
            model = WeatherModel.AUTO,
            fetchedAtEpochMillis = 0L,
            timezone = "Europe/Bucharest",
            utcOffsetSeconds = 10_800,
            current = current,
            hourly = hours,
            daily = listOf(
                daily(LocalDate.of(2026, 6, 14).toString(), max = yesterdayMax),
                daily(LocalDate.of(2026, 6, 15).toString(), max = todayMax),
                daily(LocalDate.of(2026, 6, 16).toString(), max = tomorrowMax),
            ),
        )
    }

    private fun daily(dateIso: String, max: Double?) = DailyWeather(
        dateIso = dateIso,
        weatherCode = 1,
        temperatureMaxC = max,
        temperatureMinC = max?.minus(8.0),
        sunriseEpochSeconds = null,
        sunsetEpochSeconds = null,
        uvIndexMax = 4.0,
        precipitationSumMm = 0.0,
        precipitationProbabilityMaxPercent = 10,
        windSpeedMaxKmh = 12.0,
        windGustsMaxKmh = 20.0,
    )

    private fun dryHour(epochSeconds: Long) = HourlyWeather(
        epochSeconds = epochSeconds,
        temperatureC = 18.0,
        relativeHumidityPercent = 55,
        dewPointC = 9.0,
        apparentTemperatureC = 18.0,
        precipitationProbabilityPercent = 10,
        precipitationMm = 0.0,
        weatherCode = 1,
        pressureMslHpa = 1016.0,
        visibilityMeters = 15_000.0,
        windSpeedKmh = 10.0,
        windDirectionDegrees = 180,
        windGustsKmh = 18.0,
        uvIndex = 3.0,
        isDay = true,
    )

    private fun rainHour(epochSeconds: Long) = dryHour(epochSeconds).copy(
        weatherCode = 61,
        precipitationMm = 1.0,
        precipitationProbabilityPercent = 70,
    )

    private fun currentWeather(
        epochSeconds: Long,
        weatherCode: Int,
        precipMm: Double,
    ) = CurrentWeather(
        epochSeconds = epochSeconds,
        temperatureC = 16.0,
        apparentTemperatureC = 15.0,
        relativeHumidityPercent = 80,
        isDay = true,
        precipitationMm = precipMm,
        weatherCode = weatherCode,
        pressureMslHpa = 1012.0,
        windSpeedKmh = 12.0,
        windDirectionDegrees = 180,
        windGustsKmh = 20.0,
    )
}
