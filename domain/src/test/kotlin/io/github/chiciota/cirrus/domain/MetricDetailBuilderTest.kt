package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.AirQuality
import io.github.chiciota.cirrus.domain.model.ChartForm
import io.github.chiciota.cirrus.domain.model.DailyWeather
import io.github.chiciota.cirrus.domain.model.HourlyAirQuality
import io.github.chiciota.cirrus.domain.model.HourlyWeather
import io.github.chiciota.cirrus.domain.model.MetricDetail
import io.github.chiciota.cirrus.domain.model.MetricKind
import io.github.chiciota.cirrus.domain.model.PollenLevels
import io.github.chiciota.cirrus.domain.model.PressureTendency
import io.github.chiciota.cirrus.domain.model.SeriesId
import io.github.chiciota.cirrus.domain.model.TimelineSlot
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.model.WeatherModel
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetricDetailBuilderTest {

    private val zone = ZoneId.of("Europe/Bucharest")
    private val start = ZonedDateTime.of(2026, 12, 27, 0, 0, 0, 0, zone)
    private val now = ZonedDateTime.of(2026, 12, 28, 12, 34, 0, 0, zone).toEpochSecond()

    @Test
    fun hourlyTimelineStartsAtCurrentHourAndHas24Slots() {
        val timeline = requireNotNull(detail(MetricKind.WIND)?.hourly)

        assertEquals(24, timeline.slots.size)
        assertEquals(12, (timeline.slots.first() as TimelineSlot.Hour).hourOfDay)
        assertEquals("2026-12-29", timeline.slots.last().dateIso)
        assertEquals(24, timeline.windDirectionsDegrees?.size)
    }

    @Test
    fun missingHourStaysNullInsteadOfZero() {
        val forecast = forecast(hour = { index, base ->
            if (index == 40) base.copy(precipitationMm = null) else base
        })
        val values = requireNotNull(detail(MetricKind.PRECIPITATION, forecast)?.hourly)
            .panels.first().series.first().values

        // Index 40 = 2026-12-28 16:00, four slots after the current hour.
        assertNull(values[4])
        assertEquals(0.0, values[5]!!, 0.0)
    }

    @Test
    fun metricWithoutAnyDataHasNoDetail() {
        val forecast = forecast(
            hour = { _, base -> base.copy(visibilityMeters = null) },
            air = null,
        )

        assertNull(detail(MetricKind.VISIBILITY, forecast))
        assertNull(detail(MetricKind.AIR_QUALITY, forecast))
        assertNull(detail(MetricKind.POLLEN, forecast))
        assertNotNull(detail(MetricKind.MOON, forecast))
    }

    @Test
    fun panelWithoutDataIsDroppedWhileTheOtherRemains() {
        val forecast = forecast(hour = { _, base -> base.copy(precipitationProbabilityPercent = null) })
        val panels = requireNotNull(detail(MetricKind.PRECIPITATION, forecast)?.hourly).panels

        assertEquals(listOf(SeriesId.PRECIPITATION_AMOUNT), panels.flatMap { it.series }.map { it.id })
    }

    @Test
    fun dailyRangeSkipsPartiallyCoveredLastDayAndPastDays() {
        // Data ends at 10:00 on the fourth day, like the ICON horizon does.
        val forecast = forecast(hour = { index, base ->
            if (index > 3 * 24 + 10) base.copy(pressureMslHpa = null) else base
        })
        val timeline = requireNotNull(detail(MetricKind.PRESSURE, forecast)?.daily)

        assertEquals(listOf("2026-12-28", "2026-12-29"), timeline.slots.map { it.dateIso })
        val series = timeline.panels.single().series.single()
        assertEquals(ChartForm.RANGE, timeline.panels.single().form)
        assertEquals(1_024.0, series.lows!!.first()!!, 0.0)
        assertEquals(1_047.0, series.values.first()!!, 0.0)
    }

    @Test
    fun pollenOutsideEuropeIsAbsentButRealZerosAreKept() {
        val zeros = PollenLevels(alder = 0.0, birch = 0.0, grass = 0.0, mugwort = null, olive = null, ragweed = null)
        val withZeros = detail(MetricKind.POLLEN, forecast(air = { it.copy(pollen = zeros) }))
        val none = PollenLevels(null, null, null, null, null, null)
        val withoutData = detail(MetricKind.POLLEN, forecast(air = { it.copy(pollen = none) }))

        assertEquals(3, requireNotNull(withZeros?.hourly).panels.size)
        assertNull(withoutData)
    }

    @Test
    fun daylightSavingDayStillProducesConsecutiveHours() {
        val springNow = ZonedDateTime.of(2027, 3, 27, 20, 0, 0, 0, zone).toEpochSecond()
        val springStart = ZonedDateTime.of(2027, 3, 26, 0, 0, 0, 0, zone)
        val timeline = requireNotNull(
            detail(MetricKind.HUMIDITY, forecast(from = springStart), at = springNow)?.hourly,
        )
        val hours = timeline.slots.map { (it as TimelineSlot.Hour).hourOfDay }

        assertEquals(24, hours.size)
        assertTrue("03:00 does not exist on 2027-03-28", 3 !in hours)
        assertTrue(timeline.panels.first().series.first().values.all { it != null })
    }

    @Test
    fun pressureTendencyComparesThreeHours() {
        assertEquals(PressureTendency.RISING, MetricDetailBuilder.pressureTendency(forecast(), now))
        val flat = forecast(hour = { _, base -> base.copy(pressureMslHpa = 1_013.0) })
        assertEquals(PressureTendency.STEADY, MetricDetailBuilder.pressureTendency(flat, now))
        val gap = forecast(hour = { index, base -> if (index == 33) base.copy(pressureMslHpa = null) else base })
        assertNull(MetricDetailBuilder.pressureTendency(gap, now))
    }

    private fun detail(
        kind: MetricKind,
        forecast: WeatherForecast = forecast(),
        at: Long = now,
    ): MetricDetail? = MetricDetailBuilder.build(kind, forecast, 44.43, 26.10, at, zone)

    private fun forecast(
        from: ZonedDateTime = start,
        hour: (Int, HourlyWeather) -> HourlyWeather = { _, base -> base },
        air: ((HourlyAirQuality) -> HourlyAirQuality)? = { it },
    ): WeatherForecast {
        val epochs = List(5 * 24) { from.toEpochSecond() + it * 3_600L }
        return WeatherForecast(
            placeId = 1L,
            model = WeatherModel.AUTO,
            fetchedAtEpochMillis = 0L,
            timezone = zone.id,
            utcOffsetSeconds = from.offset.totalSeconds,
            current = null,
            hourly = epochs.mapIndexed { index, epoch -> hour(index, hourly(index, epoch)) },
            daily = List(5) { daily(from.toLocalDate().plusDays(it.toLong())) },
            airQuality = air?.let { transform ->
                AirQuality(current = null, hourly = epochs.map { transform(airHour(it)) })
            },
        )
    }

    private fun hourly(index: Int, epoch: Long) = HourlyWeather(
        epochSeconds = epoch,
        temperatureC = 5.0,
        relativeHumidityPercent = 80,
        dewPointC = 2.0,
        apparentTemperatureC = 3.0,
        precipitationProbabilityPercent = 10,
        precipitationMm = 0.0,
        weatherCode = 3,
        pressureMslHpa = 1_000.0 + index,
        visibilityMeters = 10_000.0,
        windSpeedKmh = 7.0,
        windDirectionDegrees = 270,
        windGustsKmh = 20.0,
        uvIndex = 1.0,
        isDay = true,
    )

    private fun airHour(epoch: Long) = HourlyAirQuality(
        epochSeconds = epoch,
        europeanAqi = 41,
        usAqi = null,
        pm10 = null,
        pm25 = 12.0,
        nitrogenDioxide = null,
        ozone = null,
        pollen = PollenLevels(null, null, null, null, null, null),
    )

    private fun daily(date: LocalDate) = DailyWeather(
        dateIso = date.toString(),
        weatherCode = 3,
        temperatureMaxC = 9.0,
        temperatureMinC = 1.0,
        sunriseEpochSeconds = date.atTime(7, 51).atZone(zone).toEpochSecond(),
        sunsetEpochSeconds = date.atTime(16, 43).atZone(zone).toEpochSecond(),
        uvIndexMax = 1.2,
        precipitationSumMm = 0.4,
        precipitationProbabilityMaxPercent = 30,
        windSpeedMaxKmh = 14.0,
        windGustsMaxKmh = 31.0,
    )
}
