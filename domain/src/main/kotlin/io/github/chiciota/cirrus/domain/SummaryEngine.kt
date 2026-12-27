package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.ComparisonReference
import io.github.chiciota.cirrus.domain.model.CurrentWeather
import io.github.chiciota.cirrus.domain.model.HourlyWeather
import io.github.chiciota.cirrus.domain.model.PrecipitationTiming
import io.github.chiciota.cirrus.domain.model.SummaryEvent
import io.github.chiciota.cirrus.domain.model.TemperatureComparison
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.model.WeatherSummary
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.math.abs

object SummaryThresholds {
    const val COMPARISON_MIN_DIFF_C = 2.0
    const val EVENING_SWITCH_HOUR = 18
    const val LOOKAHEAD_HOURS = 18

    const val RAIN_MIN_PROBABILITY_PERCENT = 50
    const val RAIN_MIN_PRECIPITATION_MM = 0.2

    const val STRONG_WIND_SPEED_KMH = 40.0
    const val STRONG_WIND_GUSTS_KMH = 55.0
    const val FOG_MAX_VISIBILITY_METERS = 1_000.0
    const val FROST_MAX_TEMP_C = 0.0
    const val HIGH_UV_MIN_INDEX = 6.0

    val THUNDERSTORM_CODES = setOf(95, 96, 99)
    val FREEZING_PRECIP_CODES = setOf(56, 57, 66, 67)
    val SNOW_CODES = setOf(71, 73, 75, 77, 85, 86)
    val FOG_CODES = setOf(45, 48)
    val RAIN_CODES = setOf(51, 53, 55, 61, 63, 65, 80, 81, 82)
}

/**
 * Generates a structured one-line daily weather summary from a [WeatherForecast].
 *
 * Part 1 compares today's daily high against yesterday's (or tomorrow's against today's from 18:00
 * local time onward). Differences strictly below 2°C are reported as similar.
 *
 * Part 2 picks the highest-priority weather event within the next 18 hours in strict order:
 * thunderstorm, freezing rain, snow, rain, strong wind, fog, frost, high UV — or [SummaryEvent.None]
 * when none occur. Hours are always reported as whole local hours (0..23).
 */
object SummaryEngine {

    fun generate(
        forecast: WeatherForecast,
        nowEpochSeconds: Long,
    ): WeatherSummary {
        val zoneId = resolveZoneId(forecast.timezone, forecast.utcOffsetSeconds)
        val comparison = computeComparison(forecast, nowEpochSeconds, zoneId)
        val event = computeEvent(forecast, nowEpochSeconds, zoneId)
        return WeatherSummary(comparison = comparison, event = event)
    }

    private fun computeComparison(
        forecast: WeatherForecast,
        nowEpochSeconds: Long,
        zoneId: ZoneId,
    ): TemperatureComparison {
        val localNow = Instant.ofEpochSecond(nowEpochSeconds).atZone(zoneId)
        val today = localNow.toLocalDate()
        val isEvening = localNow.hour >= SummaryThresholds.EVENING_SWITCH_HOUR

        val (reference, targetDate, baselineDate) = if (isEvening) {
            Triple(ComparisonReference.TOMORROW_VS_TODAY, today.plusDays(1), today)
        } else {
            Triple(ComparisonReference.TODAY_VS_YESTERDAY, today, today.minusDays(1))
        }

        val dailyByDate = forecast.daily.associateBy { it.dateIso }
        val targetMax = dailyByDate[targetDate.toString()]?.temperatureMaxC
        val baselineMax = dailyByDate[baselineDate.toString()]?.temperatureMaxC
        if (targetMax == null || baselineMax == null) {
            return TemperatureComparison.Unavailable
        }

        val diff = targetMax - baselineMax
        return when {
            abs(diff) < SummaryThresholds.COMPARISON_MIN_DIFF_C ->
                TemperatureComparison.Similar(reference)
            diff > 0.0 ->
                TemperatureComparison.Warmer(deltaCelsius = diff, reference = reference)
            else ->
                TemperatureComparison.Colder(deltaCelsius = abs(diff), reference = reference)
        }
    }

    private fun computeEvent(
        forecast: WeatherForecast,
        nowEpochSeconds: Long,
        zoneId: ZoneId,
    ): SummaryEvent {
        val currentHourStart = Instant.ofEpochSecond(nowEpochSeconds)
            .atZone(zoneId)
            .truncatedTo(ChronoUnit.HOURS)
            .toEpochSecond()
        val windowEndExclusive = nowEpochSeconds + SummaryThresholds.LOOKAHEAD_HOURS * 3_600L

        val windowHours = forecast.hourly
            .filter { it.epochSeconds in currentHourStart until windowEndExclusive }
            .sortedBy { it.epochSeconds }

        val currentHourSlot = windowHours.firstOrNull { it.epochSeconds == currentHourStart }
        val futureHours = windowHours.filter { it.epochSeconds > currentHourStart }
        val current = forecast.current

        // 1. Thunderstorm
        detectSimpleEvent(
            isCurrentActive = current?.weatherCode in SummaryThresholds.THUNDERSTORM_CODES,
            currentHourSlot = currentHourSlot,
            futureHours = futureHours,
            zoneId = zoneId,
            predicate = ::isThunderstorm,
        )?.let { return SummaryEvent.Thunderstorm(it.hourOrNull) }

        // 2. Freezing precipitation (polei)
        detectSimpleEvent(
            isCurrentActive = current?.weatherCode in SummaryThresholds.FREEZING_PRECIP_CODES,
            currentHourSlot = currentHourSlot,
            futureHours = futureHours,
            zoneId = zoneId,
            predicate = ::isFreezingPrecipitation,
        )?.let { return SummaryEvent.FreezingRain(it.hourOrNull) }

        // 3. Snow
        detectPrecipitationEvent(
            isCurrentActive = isCurrentSnowing(current),
            currentHourSlot = currentHourSlot,
            futureHours = futureHours,
            zoneId = zoneId,
            predicate = ::isSnow,
        )?.let { return SummaryEvent.Snow(it) }

        // 4. Rain
        detectPrecipitationEvent(
            isCurrentActive = isCurrentRaining(current),
            currentHourSlot = currentHourSlot,
            futureHours = futureHours,
            zoneId = zoneId,
            predicate = ::isRain,
        )?.let { return SummaryEvent.Rain(it) }

        // 5. Strong wind
        detectSimpleEvent(
            isCurrentActive = isCurrentWindy(current),
            currentHourSlot = currentHourSlot,
            futureHours = futureHours,
            zoneId = zoneId,
            predicate = ::isStrongWind,
        )?.let { return SummaryEvent.StrongWind(it.hourOrNull) }

        // 6. Fog
        detectSimpleEvent(
            isCurrentActive = isCurrentFog(current),
            currentHourSlot = currentHourSlot,
            futureHours = futureHours,
            zoneId = zoneId,
            predicate = ::isFog,
        )?.let { return SummaryEvent.Fog(it.hourOrNull) }

        // 7. Frost
        detectSimpleEvent(
            isCurrentActive = current?.temperatureC?.let { it <= SummaryThresholds.FROST_MAX_TEMP_C } == true,
            currentHourSlot = currentHourSlot,
            futureHours = futureHours,
            zoneId = zoneId,
            predicate = ::isFrost,
        )?.let { return SummaryEvent.Frost(it.hourOrNull) }

        // 8. High UV
        detectSimpleEvent(
            isCurrentActive = current?.uvIndex?.let { it >= SummaryThresholds.HIGH_UV_MIN_INDEX } == true,
            currentHourSlot = currentHourSlot,
            futureHours = futureHours,
            zoneId = zoneId,
            predicate = ::isHighUv,
        )?.let { return SummaryEvent.HighUv(it.hourOrNull) }

        return SummaryEvent.None
    }

    private data class SimpleMatch(val hourOrNull: Int?)

    private fun detectSimpleEvent(
        isCurrentActive: Boolean,
        currentHourSlot: HourlyWeather?,
        futureHours: List<HourlyWeather>,
        zoneId: ZoneId,
        predicate: (HourlyWeather) -> Boolean,
    ): SimpleMatch? {
        if (isCurrentActive || (currentHourSlot != null && predicate(currentHourSlot))) {
            return SimpleMatch(hourOrNull = null)
        }
        val firstMatch = futureHours.firstOrNull(predicate) ?: return null
        return SimpleMatch(hourOrNull = localHour(firstMatch.epochSeconds, zoneId))
    }

    private fun detectPrecipitationEvent(
        isCurrentActive: Boolean,
        currentHourSlot: HourlyWeather?,
        futureHours: List<HourlyWeather>,
        zoneId: ZoneId,
        predicate: (HourlyWeather) -> Boolean,
    ): PrecipitationTiming? {
        val activeNow = isCurrentActive || (currentHourSlot != null && predicate(currentHourSlot))
        if (activeNow) {
            val firstDryHour = futureHours.firstOrNull { !predicate(it) }
            return if (firstDryHour != null) {
                PrecipitationTiming.StopsAt(localHour(firstDryHour.epochSeconds, zoneId))
            } else {
                PrecipitationTiming.Continues
            }
        }
        val firstMatch = futureHours.firstOrNull(predicate) ?: return null
        return PrecipitationTiming.StartsAfter(localHour(firstMatch.epochSeconds, zoneId))
    }

    private fun isThunderstorm(hour: HourlyWeather): Boolean =
        hour.weatherCode in SummaryThresholds.THUNDERSTORM_CODES

    private fun isFreezingPrecipitation(hour: HourlyWeather): Boolean =
        hour.weatherCode in SummaryThresholds.FREEZING_PRECIP_CODES

    private fun isSnow(hour: HourlyWeather): Boolean {
        if (hour.weatherCode !in SummaryThresholds.SNOW_CODES) return false
        val precipOk = hour.precipitationMm == null ||
            hour.precipitationMm >= SummaryThresholds.RAIN_MIN_PRECIPITATION_MM
        val probOk = hour.precipitationProbabilityPercent == null ||
            hour.precipitationProbabilityPercent >= SummaryThresholds.RAIN_MIN_PROBABILITY_PERCENT
        return precipOk && probOk
    }

    private fun isCurrentSnowing(current: CurrentWeather?): Boolean {
        if (current == null || current.weatherCode !in SummaryThresholds.SNOW_CODES) return false
        return current.precipitationMm == null ||
            current.precipitationMm >= SummaryThresholds.RAIN_MIN_PRECIPITATION_MM
    }

    private fun isRain(hour: HourlyWeather): Boolean {
        if (isThunderstorm(hour) || isFreezingPrecipitation(hour) || hour.weatherCode in SummaryThresholds.SNOW_CODES) {
            return false
        }
        val precip = hour.precipitationMm ?: return false
        val prob = hour.precipitationProbabilityPercent ?: return false
        return precip >= SummaryThresholds.RAIN_MIN_PRECIPITATION_MM &&
            prob >= SummaryThresholds.RAIN_MIN_PROBABILITY_PERCENT
    }

    private fun isCurrentRaining(current: CurrentWeather?): Boolean {
        if (current == null) return false
        val code = current.weatherCode
        if (code in SummaryThresholds.THUNDERSTORM_CODES ||
            code in SummaryThresholds.FREEZING_PRECIP_CODES ||
            code in SummaryThresholds.SNOW_CODES
        ) {
            return false
        }
        val precip = current.precipitationMm
        if (precip != null && precip >= SummaryThresholds.RAIN_MIN_PRECIPITATION_MM) {
            return true
        }
        return precip == null && code in SummaryThresholds.RAIN_CODES
    }

    private fun isStrongWind(hour: HourlyWeather): Boolean {
        val speed = hour.windSpeedKmh
        val gusts = hour.windGustsKmh
        return (speed != null && speed >= SummaryThresholds.STRONG_WIND_SPEED_KMH) ||
            (gusts != null && gusts >= SummaryThresholds.STRONG_WIND_GUSTS_KMH)
    }

    private fun isCurrentWindy(current: CurrentWeather?): Boolean {
        if (current == null) return false
        val speed = current.windSpeedKmh
        val gusts = current.windGustsKmh
        return (speed != null && speed >= SummaryThresholds.STRONG_WIND_SPEED_KMH) ||
            (gusts != null && gusts >= SummaryThresholds.STRONG_WIND_GUSTS_KMH)
    }

    private fun isFog(hour: HourlyWeather): Boolean {
        if (hour.weatherCode in SummaryThresholds.FOG_CODES) return true
        val vis = hour.visibilityMeters
        return vis != null && vis < SummaryThresholds.FOG_MAX_VISIBILITY_METERS
    }

    private fun isCurrentFog(current: CurrentWeather?): Boolean {
        if (current == null) return false
        if (current.weatherCode in SummaryThresholds.FOG_CODES) return true
        val vis = current.visibilityMeters
        return vis != null && vis < SummaryThresholds.FOG_MAX_VISIBILITY_METERS
    }

    private fun isFrost(hour: HourlyWeather): Boolean {
        val temp = hour.temperatureC
        return temp != null && temp <= SummaryThresholds.FROST_MAX_TEMP_C
    }

    private fun isHighUv(hour: HourlyWeather): Boolean {
        val uv = hour.uvIndex
        return uv != null && uv >= SummaryThresholds.HIGH_UV_MIN_INDEX
    }

    private fun localHour(epochSeconds: Long, zoneId: ZoneId): Int =
        Instant.ofEpochSecond(epochSeconds).atZone(zoneId).hour

    private fun resolveZoneId(timezone: String, utcOffsetSeconds: Int): ZoneId = try {
        if (timezone.isNotBlank()) ZoneId.of(timezone) else ZoneOffset.ofTotalSeconds(utcOffsetSeconds)
    } catch (_: Exception) {
        ZoneOffset.ofTotalSeconds(utcOffsetSeconds)
    }
}
