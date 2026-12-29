package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.model.WeatherModel

object ForecastFreshness {
    const val STALE_THRESHOLD_MILLIS: Long = 30L * 60L * 1_000L

    fun needsRefresh(
        cachedFetchedAtEpochMillis: Long?,
        cachedModel: WeatherModel?,
        requestedModel: WeatherModel,
        nowEpochMillis: Long,
    ): Boolean {
        if (cachedFetchedAtEpochMillis == null || cachedModel == null) return true
        if (cachedModel != requestedModel) return true
        val ageMillis = nowEpochMillis - cachedFetchedAtEpochMillis
        return ageMillis < 0L || ageMillis >= STALE_THRESHOLD_MILLIS
    }
}

/** Measured conditions are "now" only for a while; after that the forecast for the hour is better. */
private const val CURRENT_VALID_SECONDS = 90L * 60L

fun WeatherForecast.withoutOutdatedCurrent(nowEpochSeconds: Long): WeatherForecast {
    val measuredAt = current?.epochSeconds ?: return this
    return if (nowEpochSeconds - measuredAt > CURRENT_VALID_SECONDS) copy(current = null) else this
}
