package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.BackgroundSettings
import io.github.chiciota.cirrus.domain.model.HourlyWeather
import io.github.chiciota.cirrus.domain.model.PrecipitationType
import io.github.chiciota.cirrus.domain.model.ThresholdEvent
import io.github.chiciota.cirrus.domain.model.ThresholdKind

/** Finds the next rain, frost and wind event that crosses the limits chosen by the user. */
object ThresholdRules {

    /** Long enough to announce the whole night before quiet hours begin. */
    const val LOOKAHEAD_HOURS = 12

    /** Breaks up to this long belong to the same event, so showers do not alert one by one. */
    const val MERGE_GAP_SECONDS = 3L * 3_600L

    private const val HOUR_SECONDS = 3_600L
    private const val MIN_REMAINING_SECONDS = 30L * 60L

    fun detect(
        hourly: List<HourlyWeather>,
        settings: BackgroundSettings,
        nowEpochSeconds: Long,
    ): List<ThresholdEvent> {
        val upcoming = hourly
            .filter { it.epochSeconds + HOUR_SECONDS > nowEpochSeconds }
            .sortedBy { it.epochSeconds }
        return listOfNotNull(
            if (settings.isRainAlertOn) rain(upcoming, settings.rainThreshold.mmPerHour, nowEpochSeconds) else null,
            if (settings.isFrostAlertOn) frost(upcoming, settings.frostThreshold.celsius, nowEpochSeconds) else null,
            if (settings.isWindAlertOn) wind(upcoming, settings.windThreshold.gustsKmh, nowEpochSeconds) else null,
        )
    }

    private fun rain(hours: List<HourlyWeather>, limitMm: Double, now: Long): ThresholdEvent? {
        val event = nextEvent(hours, now) { hour ->
            val amount = hour.precipitationMm
            val probability = hour.precipitationProbabilityPercent
            amount != null && amount >= limitMm &&
                probability != null && probability >= SummaryThresholds.RAIN_MIN_PROBABILITY_PERCENT
        } ?: return null
        return ThresholdEvent(
            kind = ThresholdKind.RAIN,
            startEpochSeconds = event.first().epochSeconds,
            endEpochSeconds = event.last().epochSeconds + HOUR_SECONDS,
            peak = event.maxOf { it.precipitationMm ?: 0.0 },
            maxProbabilityPercent = event.mapNotNull { it.precipitationProbabilityPercent }.maxOrNull(),
            precipitationType = event.maxOf { precipitationType(it.weatherCode) },
        )
    }

    private fun frost(hours: List<HourlyWeather>, limitC: Double, now: Long): ThresholdEvent? {
        val event = nextEvent(hours, now) { hour -> hour.temperatureC?.let { it <= limitC } == true }
            ?: return null
        return ThresholdEvent(
            kind = ThresholdKind.FROST,
            startEpochSeconds = event.first().epochSeconds,
            endEpochSeconds = event.last().epochSeconds + HOUR_SECONDS,
            peak = event.mapNotNull { it.temperatureC }.min(),
        )
    }

    private fun wind(hours: List<HourlyWeather>, limitKmh: Double, now: Long): ThresholdEvent? {
        val event = nextEvent(hours, now) { hour -> hour.gustsOrSpeed()?.let { it >= limitKmh } == true }
            ?: return null
        return ThresholdEvent(
            kind = ThresholdKind.WIND,
            startEpochSeconds = event.first().epochSeconds,
            endEpochSeconds = event.last().epochSeconds + HOUR_SECONDS,
            peak = event.mapNotNull { it.gustsOrSpeed() }.max(),
        )
    }

    /** Matching hours of the first event that starts inside the window and is not almost over. */
    private fun nextEvent(
        hours: List<HourlyWeather>,
        now: Long,
        matches: (HourlyWeather) -> Boolean,
    ): List<HourlyWeather>? {
        val events = mutableListOf<MutableList<HourlyWeather>>()
        for (hour in hours) {
            if (!matches(hour)) continue
            val previousEnd = events.lastOrNull()?.last()?.epochSeconds?.plus(HOUR_SECONDS)
            if (previousEnd != null && hour.epochSeconds - previousEnd <= MERGE_GAP_SECONDS) {
                events.last() += hour
            } else {
                events += mutableListOf(hour)
            }
        }
        return events.firstOrNull { event ->
            event.first().epochSeconds < now + LOOKAHEAD_HOURS * HOUR_SECONDS &&
                event.last().epochSeconds + HOUR_SECONDS > now + MIN_REMAINING_SECONDS
        }
    }

    private fun HourlyWeather.gustsOrSpeed(): Double? = windGustsKmh ?: windSpeedKmh

    private fun precipitationType(weatherCode: Int?): PrecipitationType = when (weatherCode) {
        in SummaryThresholds.THUNDERSTORM_CODES -> PrecipitationType.THUNDERSTORM
        in SummaryThresholds.FREEZING_PRECIP_CODES -> PrecipitationType.FREEZING_RAIN
        in SummaryThresholds.SNOW_CODES -> PrecipitationType.SNOW
        else -> PrecipitationType.RAIN
    }
}
