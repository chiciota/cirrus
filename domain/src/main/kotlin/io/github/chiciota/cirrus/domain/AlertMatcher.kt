package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.PlaceAlert
import io.github.chiciota.cirrus.domain.model.WeatherAlert

/** Picks the official warnings that concern one county, strictly by NUTS3 code. */
object AlertMatcher {

    /** A warning without an end is trusted for this long after it starts. */
    private const val OPEN_ENDED_SECONDS = 24L * 3_600L

    /** Warnings sent closer together than this belong to the same bulletin. */
    private const val SAME_BULLETIN_SECONDS = 10L * 60L

    /**
     * Warnings for [countyCode] that are in force or still to come, most severe first; among equal
     * levels, those already in force come first, then the earliest.
     */
    fun match(
        alerts: List<WeatherAlert>,
        countyCode: String?,
        nowEpochSeconds: Long,
    ): List<PlaceAlert> {
        if (countyCode == null) return emptyList()
        val local = alerts.filter { countyCode in it.countyCodes }
        return local
            .filter { alert -> local.none { it.replaces(alert) } }
            .filter { it.endEpochSeconds() > nowEpochSeconds }
            .map { PlaceAlert(alert = it, isInForce = it.onsetEpochSeconds <= nowEpochSeconds) }
            .sortedWith(
                compareByDescending<PlaceAlert> { it.alert.level.code }
                    .thenByDescending { it.isInForce }
                    .thenBy { it.alert.onsetEpochSeconds }
                    .thenBy { it.alert.id },
            )
    }

    /**
     * The Romanian service does not mark updates: every bulletin is a new "Alert" and the previous
     * one stays in the feed, sometimes with another colour for the same hours. A newer bulletin
     * therefore wins when, for the same hazard, it covers everything the older one had left.
     */
    private fun WeatherAlert.replaces(older: WeatherAlert): Boolean {
        if (hazard != older.hazard) return false
        if (sentEpochSeconds - older.sentEpochSeconds <= SAME_BULLETIN_SECONDS) return false
        val remainingStart = maxOf(older.onsetEpochSeconds, sentEpochSeconds)
        return onsetEpochSeconds <= remainingStart && endEpochSeconds() >= older.endEpochSeconds()
    }

    private fun WeatherAlert.endEpochSeconds(): Long =
        expiresEpochSeconds ?: (onsetEpochSeconds + OPEN_ENDED_SECONDS)
}
