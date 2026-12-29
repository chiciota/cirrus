package io.github.chiciota.cirrus.ui.home

import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoTimeParser
import io.github.chiciota.cirrus.data.repository.AlertFeed
import io.github.chiciota.cirrus.domain.AlertMatcher
import io.github.chiciota.cirrus.domain.AstronomyCalculator
import io.github.chiciota.cirrus.domain.ForecastSupplementer
import io.github.chiciota.cirrus.domain.MetricDetailBuilder
import io.github.chiciota.cirrus.domain.SummaryEngine
import io.github.chiciota.cirrus.domain.WeatherAtmosphereClassifier
import io.github.chiciota.cirrus.domain.model.DailyWeather
import io.github.chiciota.cirrus.domain.model.HourlyWeather
import io.github.chiciota.cirrus.domain.model.MetricKind
import io.github.chiciota.cirrus.domain.model.MetricTimeline
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.domain.model.SeriesId
import io.github.chiciota.cirrus.domain.model.SunDay
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.withoutOutdatedCurrent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

object HomeUiMapper {

    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    private const val SECONDS_PER_HOUR = 3_600L
    private const val SUN_SAMPLES = 48

    fun mapToContent(
        place: SavedPlace,
        storedForecast: WeatherForecast,
        nowEpochMillis: Long,
        displayZoneId: ZoneId,
        isOffline: Boolean,
        alerts: PlaceAlerts = PlaceAlerts(),
        nearbyBorders: List<FloatArray> = emptyList(),
    ): HomeUiState.Content {
        val nowEpochSeconds = nowEpochMillis / 1_000L
        val forecast = storedForecast.withoutOutdatedCurrent(nowEpochSeconds)
        val cityZone = OpenMeteoTimeParser.resolveZoneId(forecast.timezone, forecast.utcOffsetSeconds)
        val localNow = Instant.ofEpochSecond(nowEpochSeconds).atZone(cityZone)
        val todayDate = localNow.toLocalDate()
        val todayIso = todayDate.toString()

        val atmosphere = WeatherAtmosphereClassifier.classify(forecast, nowEpochSeconds)
        val summary = SummaryEngine.generate(forecast, nowEpochSeconds)

        val currentHourStart = localNow.truncatedTo(ChronoUnit.HOURS).toEpochSecond()
        val currentHourSlot = ForecastSupplementer.findClosestHourAtOrBefore(
            forecast.hourly,
            nowEpochSeconds,
        )

        val next24Hours = forecast.hourly
            .filter { it.epochSeconds >= currentHourStart }
            .sortedBy { it.epochSeconds }
            .take(24)
            .mapIndexed { index, hour ->
                val zoned = Instant.ofEpochSecond(hour.epochSeconds).atZone(cityZone)
                val isNow = index == 0 && hour.epochSeconds == currentHourStart
                // "Now" has to say the same as the large temperature above it.
                val measured = forecast.current.takeIf { isNow }
                HourlyForecastItem(
                    epochSeconds = hour.epochSeconds,
                    hourOfDay = zoned.hour,
                    isNow = isNow,
                    weatherCode = measured?.weatherCode ?: hour.weatherCode,
                    isDay = measured?.isDay ?: hour.isDay ?: true,
                    temperatureC = measured?.temperatureC ?: hour.temperatureC,
                    precipitationProbabilityPercent = hour.precipitationProbabilityPercent,
                )
            }

        val upcomingDaily = forecast.daily.filter { day ->
            val parsed = parseLocalDateOrNull(day.dateIso)
            parsed == null || !parsed.isBefore(todayDate)
        }
        val now = forecast.current?.temperatureC ?: currentHourSlot?.temperatureC
        val weekMin = upcomingDaily.mapNotNull { it.temperatureMinC }.minOrNull() ?: 0.0
        val weekMax = upcomingDaily.mapNotNull { it.temperatureMaxC }.maxOrNull() ?: 10.0

        val dailyItems = upcomingDaily.map { day ->
            DailyForecastItem(
                dateIso = day.dateIso,
                isToday = day.dateIso == todayIso,
                weatherCode = day.weatherCode,
                minTempC = day.temperatureMinC,
                maxTempC = day.temperatureMaxC,
                precipitationProbabilityMaxPercent = day.precipitationProbabilityMaxPercent,
                weekMinC = weekMin,
                weekMaxC = weekMax,
                currentTempC = now.takeIf { day.dateIso == todayIso },
            )
        }

        val todayDaily = forecast.daily.firstOrNull { it.dateIso == todayIso }
        val metrics = buildMetrics(
            place = place,
            forecast = forecast,
            currentHourSlot = currentHourSlot,
            todayDaily = todayDaily,
            nowEpochSeconds = nowEpochSeconds,
            cityZone = cityZone,
        )

        val updatedLabel = Instant.ofEpochMilli(forecast.fetchedAtEpochMillis)
            .atZone(displayZoneId)
            .format(timeFormatter)

        val current = forecast.current
        return HomeUiState.Content(
            place = place,
            zone = cityZone,
            atmosphere = atmosphere,
            currentTemperatureC = current?.temperatureC ?: currentHourSlot?.temperatureC,
            apparentTemperatureC = current?.apparentTemperatureC ?: currentHourSlot?.apparentTemperatureC,
            todayHighC = todayDaily?.temperatureMaxC,
            todayLowC = todayDaily?.temperatureMinC,
            currentWeatherCode = current?.weatherCode ?: currentHourSlot?.weatherCode,
            isDay = current?.isDay ?: currentHourSlot?.isDay ?: true,
            summary = summary,
            hourly = next24Hours,
            daily = dailyItems,
            metrics = metrics,
            alerts = alerts,
            isOffline = isOffline,
            updatedTimeLabel = updatedLabel,
            nearbyBorders = nearbyBorders,
        )
    }

    fun mapAlerts(
        place: SavedPlace,
        feed: AlertFeed?,
        countyNames: Map<String, String>,
        nowEpochMillis: Long,
    ): PlaceAlerts {
        val countyCode = place.countyCode ?: return PlaceAlerts()
        val nowEpochSeconds = nowEpochMillis / 1_000L
        return PlaceAlerts(
            items = AlertMatcher.match(feed?.alerts.orEmpty(), countyCode, nowEpochSeconds),
            countyName = countyNames[countyCode],
            isUnavailable = feed?.isUnavailable ?: false,
            lastCheckedEpochSeconds = feed?.fetchedAtEpochMillis?.div(1_000L),
            // Whole minutes, so an update with nothing new stays equal to the one on the screen.
            evaluatedAtEpochSeconds = nowEpochSeconds - nowEpochSeconds % 60L,
        )
    }

    private fun buildMetrics(
        place: SavedPlace,
        forecast: WeatherForecast,
        currentHourSlot: HourlyWeather?,
        todayDaily: DailyWeather?,
        nowEpochSeconds: Long,
        cityZone: ZoneId,
    ): List<WeatherMetricItem> = buildList {
        val current = forecast.current
        fun hourly(kind: MetricKind): MetricTimeline? = MetricDetailBuilder
            .build(kind, forecast, place.latitude, place.longitude, nowEpochSeconds, cityZone)
            ?.hourly

        /** With [now], the value written on the card, a line and its range start where the card does. */
        fun next24Hours(kind: MetricKind, now: Double? = null): List<Double?> =
            hourly(kind)?.panels?.first()?.series?.first()?.values.orEmpty()
                .mapIndexed { index, value -> if (index == 0) now ?: value else value }

        hourly(MetricKind.PRECIPITATION)?.let { timeline ->
            val series = timeline.panels.flatMap { it.series }.associate { it.id to it.values }
            val amounts = series[SeriesId.PRECIPITATION_AMOUNT] ?: return@let
            add(
                WeatherMetricItem.Precipitation(
                    totalMm = amounts.filterNotNull().sum(),
                    maxProbabilityPercent = series[SeriesId.PRECIPITATION_PROBABILITY]
                        ?.filterNotNull()?.maxOrNull()?.roundToInt(),
                    hourlyMm = amounts,
                    firstHourOfDay = Instant.ofEpochSecond(nowEpochSeconds).atZone(cityZone).hour,
                ),
            )
        }

        (current?.windSpeedKmh ?: currentHourSlot?.windSpeedKmh)?.let { speed ->
            add(
                WeatherMetricItem.Wind(
                    speedKmh = speed,
                    gustsKmh = current?.windGustsKmh ?: currentHourSlot?.windGustsKmh,
                    directionDegrees = current?.windDirectionDegrees
                        ?: currentHourSlot?.windDirectionDegrees,
                ),
            )
        }

        (current?.uvIndex ?: currentHourSlot?.uvIndex ?: todayDaily?.uvIndexMax)?.let { uv ->
            add(WeatherMetricItem.Uv(uv, next24Hours(MetricKind.UV).filterNotNull().maxOrNull()))
        }

        val currentAirSlot = forecast.airQuality?.hourly
            ?.lastOrNull { it.epochSeconds in (nowEpochSeconds - SECONDS_PER_HOUR + 1)..nowEpochSeconds }
        // Once a new hour has started, its forecast is closer to now than the last measured value.
        val currentAir = forecast.airQuality?.current
            ?.takeIf { it.epochSeconds >= (currentAirSlot?.epochSeconds ?: it.epochSeconds) }
        (currentAir?.europeanAqi ?: currentAirSlot?.europeanAqi)?.let { aqi ->
            add(WeatherMetricItem.AirQuality(europeanAqi = aqi))
        }

        (current?.relativeHumidityPercent ?: currentHourSlot?.relativeHumidityPercent)?.let { humidity ->
            add(
                WeatherMetricItem.Humidity(
                    percent = humidity,
                    dewPointC = current?.dewPointC ?: currentHourSlot?.dewPointC,
                ),
            )
        }

        (current?.pressureMslHpa ?: currentHourSlot?.pressureMslHpa)?.let { pressure ->
            add(
                WeatherMetricItem.Pressure(
                    hpa = pressure,
                    tendency = MetricDetailBuilder.pressureTendency(forecast, nowEpochSeconds),
                    next24HoursHpa = next24Hours(MetricKind.PRESSURE, pressure),
                ),
            )
        }

        (current?.visibilityMeters ?: currentHourSlot?.visibilityMeters)?.let { visibility ->
            add(
                WeatherMetricItem.Visibility(
                    meters = visibility,
                    next24HoursMeters = next24Hours(MetricKind.VISIBILITY, visibility),
                ),
            )
        }

        val pollen = currentAir?.pollen?.takeIf { it.hasAnyData() } ?: currentAirSlot?.pollen
        if (pollen != null) {
            MetricDetailBuilder.POLLEN_SERIES
                .mapNotNull { (id, level) -> level(pollen)?.let { id to it } }
                .maxByOrNull { (_, grains) -> grains }
                ?.let { (id, grains) ->
                    val isExpectedLater = hourly(MetricKind.POLLEN)?.panels.orEmpty()
                        .flatMap { it.series }
                        .any { series -> series.values.any { it != null && it.roundToInt() > 0 } }
                    add(WeatherMetricItem.Pollen(id, grains, isExpectedLater))
                }
        }

        buildSun(place, todayDaily, nowEpochSeconds, cityZone)?.let(::add)

        add(
            WeatherMetricItem.Moon(
                info = AstronomyCalculator.moonInfo(place.latitude, place.longitude, nowEpochSeconds),
                isSouthernHemisphere = place.latitude < 0.0,
            ),
        )
    }

    private fun buildSun(
        place: SavedPlace,
        todayDaily: DailyWeather?,
        nowEpochSeconds: Long,
        cityZone: ZoneId,
    ): WeatherMetricItem.Sun? {
        val sunDay = todayDaily?.let(AstronomyCalculator::sunDay) ?: return null
        val today = sunDay as? SunDay.Regular

        fun label(epochSeconds: Long): String =
            Instant.ofEpochSecond(epochSeconds).atZone(cityZone).format(timeFormatter)

        val midnight = Instant.ofEpochSecond(nowEpochSeconds).atZone(cityZone)
            .toLocalDate().atStartOfDay(cityZone)
        val start = midnight.toEpochSecond()
        val length = midnight.plusDays(1).toEpochSecond() - start
        return WeatherMetricItem.Sun(
            day = sunDay,
            sunriseTime = today?.let { label(it.sunriseEpochSeconds) },
            sunsetTime = today?.let { label(it.sunsetEpochSeconds) },
            altitudesDegrees = List(SUN_SAMPLES + 1) { index ->
                AstronomyCalculator.sunAltitudeDegrees(
                    place.latitude,
                    place.longitude,
                    start + length * index / SUN_SAMPLES,
                )
            },
            dayProgress = (nowEpochSeconds - start).toFloat() / length,
        )
    }

    private fun parseLocalDateOrNull(iso: String): LocalDate? = try {
        LocalDate.parse(iso)
    } catch (_: Exception) {
        null
    }
}
