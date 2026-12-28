package io.github.chiciota.cirrus.domain

object AlertFreshness {
    const val STALE_THRESHOLD_MILLIS: Long = 15L * 60L * 1_000L

    /** Warnings can change quickly, so they age faster than forecasts and a failure is retried. */
    fun needsRefresh(
        lastSuccessEpochMillis: Long?,
        lastAttemptFailed: Boolean,
        nowEpochMillis: Long,
    ): Boolean {
        if (lastSuccessEpochMillis == null || lastAttemptFailed) return true
        return nowEpochMillis - lastSuccessEpochMillis !in 0L until STALE_THRESHOLD_MILLIS
    }
}
