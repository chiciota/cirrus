package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.ChartForm
import io.github.chiciota.cirrus.domain.model.ChartPanel
import io.github.chiciota.cirrus.domain.model.ChartSeries
import io.github.chiciota.cirrus.domain.model.DailyWeather
import io.github.chiciota.cirrus.domain.model.HourlyAirQuality
import io.github.chiciota.cirrus.domain.model.HourlyWeather
import io.github.chiciota.cirrus.domain.model.MetricDetail
import io.github.chiciota.cirrus.domain.model.MetricKind
import io.github.chiciota.cirrus.domain.model.MetricTimeline
import io.github.chiciota.cirrus.domain.model.PollenLevels
import io.github.chiciota.cirrus.domain.model.PressureTendency
import io.github.chiciota.cirrus.domain.model.SeriesId
import io.github.chiciota.cirrus.domain.model.SunDay
import io.github.chiciota.cirrus.domain.model.TimelineSlot
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Turns a cached forecast into chart-ready 24-hour and daily timelines.
 *
 * Values are passed through unmodified in metric units. Missing values stay `null`, panels without
 * any value are dropped, and a timeline without panels is `null`.
 */
object MetricDetailBuilder {

    const val HOURLY_SLOTS = 24
    const val MOON_DAYS = 30

    /** A daily low/high derived from hours is only shown when the day is (almost) fully covered. */
    const val MIN_HOURS_FOR_DAILY_AGGREGATE = 20

    private const val SECONDS_PER_HOUR = 3_600L
    private const val PRESSURE_TREND_HOURS = 3L
    private const val PRESSURE_TREND_THRESHOLD_HPA = 1.0

    val POLLEN_SERIES: List<Pair<SeriesId, (PollenLevels) -> Double?>> = listOf(
        SeriesId.POLLEN_ALDER to PollenLevels::alder,
        SeriesId.POLLEN_BIRCH to PollenLevels::birch,
        SeriesId.POLLEN_GRASS to PollenLevels::grass,
        SeriesId.POLLEN_MUGWORT to PollenLevels::mugwort,
        SeriesId.POLLEN_OLIVE to PollenLevels::olive,
        SeriesId.POLLEN_RAGWEED to PollenLevels::ragweed,
    )

    fun build(
        kind: MetricKind,
        forecast: WeatherForecast,
        latitude: Double,
        longitude: Double,
        nowEpochSeconds: Long,
        zone: ZoneId,
    ): MetricDetail? {
        val source = Source(forecast, latitude, longitude, nowEpochSeconds, zone)
        val detail = MetricDetail(
            kind = kind,
            hourly = source.hourly(kind),
            daily = source.daily(kind),
        )
        return detail.takeIf { it.hourly != null || it.daily != null }
    }

    /** Change over the last three hours, or `null` when either end is missing. */
    fun pressureTendency(forecast: WeatherForecast, nowEpochSeconds: Long): PressureTendency? {
        val current = ForecastSupplementer.findClosestHourAtOrBefore(forecast.hourly, nowEpochSeconds)
            ?: return null
        val earlierEpoch = current.epochSeconds - PRESSURE_TREND_HOURS * SECONDS_PER_HOUR
        val earlier = forecast.hourly.firstOrNull { it.epochSeconds == earlierEpoch }
        val now = current.pressureMslHpa ?: return null
        val change = now - (earlier?.pressureMslHpa ?: return null)
        return when {
            change >= PRESSURE_TREND_THRESHOLD_HPA -> PressureTendency.RISING
            change <= -PRESSURE_TREND_THRESHOLD_HPA -> PressureTendency.FALLING
            else -> PressureTendency.STEADY
        }
    }

    private class Source(
        private val forecast: WeatherForecast,
        private val latitude: Double,
        private val longitude: Double,
        nowEpochSeconds: Long,
        private val zone: ZoneId,
    ) {
        private val now = Instant.ofEpochSecond(nowEpochSeconds).atZone(zone)
        private val today: LocalDate = now.toLocalDate()

        private val hourSlots: List<TimelineSlot.Hour> = run {
            val start = now.truncatedTo(ChronoUnit.HOURS).toEpochSecond()
            List(HOURLY_SLOTS) { index ->
                val epoch = start + index * SECONDS_PER_HOUR
                val local = Instant.ofEpochSecond(epoch).atZone(zone)
                TimelineSlot.Hour(epoch, local.hour, local.toLocalDate().toString())
            }
        }

        private val hourByEpoch: Map<Long, HourlyWeather> =
            forecast.hourly.associateBy { it.epochSeconds }
        private val airByEpoch: Map<Long, HourlyAirQuality> =
            forecast.airQuality?.hourly.orEmpty().associateBy { it.epochSeconds }

        private val days: List<DailyWeather> = forecast.daily.filter { day ->
            runCatching { LocalDate.parse(day.dateIso) }.getOrNull()?.isBefore(today) == false
        }

        fun hourly(kind: MetricKind): MetricTimeline? {
            val panels = when (kind) {
                MetricKind.TEMPERATURE -> listOf(
                    line(
                        weather(SeriesId.TEMPERATURE) { it.temperatureC },
                        weather(SeriesId.APPARENT_TEMPERATURE) { it.apparentTemperatureC },
                    ),
                )

                MetricKind.PRECIPITATION -> listOf(
                    bars(weather(SeriesId.PRECIPITATION_AMOUNT) { it.precipitationMm }),
                    line(
                        weather(SeriesId.PRECIPITATION_PROBABILITY) {
                            it.precipitationProbabilityPercent?.toDouble()
                        },
                    ),
                )

                MetricKind.WIND -> listOf(
                    line(
                        weather(SeriesId.WIND_SPEED) { it.windSpeedKmh },
                        weather(SeriesId.WIND_GUSTS) { it.windGustsKmh },
                    ),
                )

                MetricKind.UV -> listOf(bars(weather(SeriesId.UV_INDEX) { it.uvIndex }))
                MetricKind.AIR_QUALITY -> listOf(
                    bars(air(SeriesId.EUROPEAN_AQI) { it.europeanAqi?.toDouble() }),
                )

                MetricKind.HUMIDITY -> listOf(
                    line(weather(SeriesId.HUMIDITY) { it.relativeHumidityPercent?.toDouble() }),
                    line(weather(SeriesId.DEW_POINT) { it.dewPointC }),
                )

                MetricKind.PRESSURE -> listOf(line(weather(SeriesId.PRESSURE) { it.pressureMslHpa }))
                MetricKind.VISIBILITY -> listOf(
                    line(weather(SeriesId.VISIBILITY) { it.visibilityMeters }),
                )

                MetricKind.POLLEN -> POLLEN_SERIES.map { (id, level) ->
                    bars(air(id) { level(it.pollen) })
                }

                MetricKind.SUN -> listOf(
                    line(
                        computed(SeriesId.SUN_ALTITUDE) {
                            AstronomyCalculator.sunAltitudeDegrees(latitude, longitude, it)
                        },
                    ),
                )

                MetricKind.MOON -> listOf(
                    line(
                        computed(SeriesId.MOON_ALTITUDE) {
                            AstronomyCalculator.moonAltitudeDegrees(latitude, longitude, it)
                        },
                    ),
                )
            }
            val directions = if (kind == MetricKind.WIND) {
                hourSlots.map { hourByEpoch[it.epochSeconds]?.windDirectionDegrees }
            } else {
                null
            }
            return timeline(hourSlots, panels)?.let { timeline ->
                val size = timeline.slots.size
                timeline.copy(
                    windDirectionsDegrees = directions?.take(size),
                    moonPhaseAnglesDegrees = if (kind == MetricKind.MOON) {
                        hourSlots.take(size)
                            .map { AstronomyCalculator.moonPhaseAngleDegrees(it.epochSeconds) }
                    } else {
                        null
                    },
                )
            }
        }

        fun daily(kind: MetricKind): MetricTimeline? {
            if (kind == MetricKind.MOON) return moonDays()
            if (kind == MetricKind.AIR_QUALITY || kind == MetricKind.POLLEN) return airDays(kind)

            val slots = days.map { TimelineSlot.Day(it.dateIso) }
            val panels = when (kind) {
                MetricKind.TEMPERATURE -> listOf(
                    ChartPanel(
                        ChartForm.RANGE,
                        listOf(
                            ChartSeries(
                                id = SeriesId.TEMPERATURE,
                                values = days.map { it.temperatureMaxC },
                                lows = days.map { it.temperatureMinC },
                            ),
                        ),
                    ),
                )

                MetricKind.PRECIPITATION -> listOf(
                    bars(daySeries(SeriesId.PRECIPITATION_AMOUNT) { it.precipitationSumMm }),
                    line(
                        daySeries(SeriesId.PRECIPITATION_PROBABILITY) {
                            it.precipitationProbabilityMaxPercent?.toDouble()
                        },
                    ),
                )

                MetricKind.WIND -> listOf(
                    line(
                        daySeries(SeriesId.WIND_SPEED) { it.windSpeedMaxKmh },
                        daySeries(SeriesId.WIND_GUSTS) { it.windGustsMaxKmh },
                    ),
                )

                MetricKind.UV -> listOf(bars(daySeries(SeriesId.UV_INDEX) { it.uvIndexMax }))
                MetricKind.HUMIDITY -> listOf(
                    hourlyRange(SeriesId.HUMIDITY) { it.relativeHumidityPercent?.toDouble() },
                    hourlyRange(SeriesId.DEW_POINT) { it.dewPointC },
                )

                MetricKind.PRESSURE -> listOf(hourlyRange(SeriesId.PRESSURE) { it.pressureMslHpa })
                MetricKind.VISIBILITY -> listOf(
                    hourlyRange(SeriesId.VISIBILITY) { it.visibilityMeters },
                )

                MetricKind.SUN -> listOf(
                    line(
                        daySeries(SeriesId.DAYLIGHT_MINUTES) { day ->
                            when (val sun = AstronomyCalculator.sunDay(day)) {
                                is SunDay.Regular -> sun.daylightMinutes
                                SunDay.PolarDay -> MINUTES_PER_DAY
                                SunDay.PolarNight -> 0.0
                                null -> null
                            }
                        },
                    ),
                )

                MetricKind.AIR_QUALITY, MetricKind.POLLEN, MetricKind.MOON -> emptyList()
            }
            return timeline(slots, panels)
        }

        private fun moonDays(): MetricTimeline? {
            val dates = List(MOON_DAYS) { today.plusDays(it.toLong()) }
            val noons = dates.map { it.atTime(LocalTime.NOON).atZone(zone).toEpochSecond() }
            val values = noons.map { AstronomyCalculator.moonIlluminatedFraction(it) * PERCENT }
            return timeline(
                slots = dates.map { TimelineSlot.Day(it.toString()) },
                panels = listOf(line(ChartSeries(SeriesId.MOON_ILLUMINATION, values))),
            )?.copy(moonPhaseAnglesDegrees = noons.map(AstronomyCalculator::moonPhaseAngleDegrees))
        }

        private fun airDays(kind: MetricKind): MetricTimeline? {
            val byDate = forecast.airQuality?.hourly.orEmpty()
                .groupBy { localDate(it.epochSeconds) }
                .filterKeys { !it.isBefore(today) }
                .toSortedMap()
            fun dailyMax(id: SeriesId, value: (HourlyAirQuality) -> Double?) = ChartSeries(
                id = id,
                values = byDate.values.map { hours ->
                    hours.mapNotNull(value)
                        .takeIf { it.size >= MIN_HOURS_FOR_DAILY_AGGREGATE }
                        ?.max()
                },
            )
            val panels = if (kind == MetricKind.AIR_QUALITY) {
                listOf(bars(dailyMax(SeriesId.EUROPEAN_AQI) { it.europeanAqi?.toDouble() }))
            } else {
                POLLEN_SERIES.map { (id, level) -> bars(dailyMax(id) { level(it.pollen) }) }
            }
            return timeline(byDate.keys.map { TimelineSlot.Day(it.toString()) }, panels)
        }

        private fun hourlyRange(id: SeriesId, value: (HourlyWeather) -> Double?): ChartPanel {
            val byDate = forecast.hourly.groupBy { localDate(it.epochSeconds).toString() }
            val covered = days.map { day ->
                byDate[day.dateIso].orEmpty()
                    .mapNotNull(value)
                    .takeIf { it.size >= MIN_HOURS_FOR_DAILY_AGGREGATE }
            }
            return ChartPanel(
                ChartForm.RANGE,
                listOf(ChartSeries(id, covered.map { it?.max() }, covered.map { it?.min() })),
            )
        }

        private fun weather(id: SeriesId, value: (HourlyWeather) -> Double?) =
            ChartSeries(id, hourSlots.map { slot -> hourByEpoch[slot.epochSeconds]?.let(value) })

        private fun air(id: SeriesId, value: (HourlyAirQuality) -> Double?) =
            ChartSeries(id, hourSlots.map { slot -> airByEpoch[slot.epochSeconds]?.let(value) })

        private fun computed(id: SeriesId, value: (Long) -> Double) =
            ChartSeries(id, hourSlots.map { value(it.epochSeconds) })

        private fun daySeries(id: SeriesId, value: (DailyWeather) -> Double?) =
            ChartSeries(id, days.map(value))

        private fun localDate(epochSeconds: Long): LocalDate =
            Instant.ofEpochSecond(epochSeconds).atZone(zone).toLocalDate()

        private fun line(vararg series: ChartSeries) = ChartPanel(ChartForm.LINE, series.toList())

        private fun bars(series: ChartSeries) = ChartPanel(ChartForm.BARS, listOf(series))

        /** Drops empty series and panels, then trims trailing slots beyond the model's horizon. */
        private fun timeline(
            slots: List<TimelineSlot>,
            panels: List<ChartPanel>,
        ): MetricTimeline? {
            val populated = panels
                .map { panel -> panel.copy(series = panel.series.filter { it.hasData }) }
                .filter { it.series.isNotEmpty() }
            if (populated.isEmpty()) return null

            val lastUsed = slots.indices.last { index ->
                populated.any { panel -> panel.series.any { it.values[index] != null } }
            }
            val size = lastUsed + 1
            return MetricTimeline(
                slots = slots.take(size),
                panels = populated.map { panel ->
                    panel.copy(
                        series = panel.series.map { series ->
                            series.copy(
                                values = series.values.take(size),
                                lows = series.lows?.take(size),
                            )
                        },
                    )
                },
            )
        }
    }

    private const val MINUTES_PER_DAY = 1_440.0
    private const val PERCENT = 100.0
}
