package io.github.chiciota.cirrus.domain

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
