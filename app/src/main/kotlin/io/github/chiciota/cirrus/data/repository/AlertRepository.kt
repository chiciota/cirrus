package io.github.chiciota.cirrus.data.repository

import android.util.Log
import io.github.chiciota.cirrus.data.local.AlertPayloadCodec
import io.github.chiciota.cirrus.data.local.dao.AlertFeedDao
import io.github.chiciota.cirrus.data.local.entity.AlertFeedEntity
import io.github.chiciota.cirrus.data.remote.meteoalarm.MeteoalarmApi
import io.github.chiciota.cirrus.data.remote.meteoalarm.MeteoalarmMapper
import io.github.chiciota.cirrus.domain.AlertFreshness
import io.github.chiciota.cirrus.domain.CountyLocator
import io.github.chiciota.cirrus.domain.model.WeatherAlert
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Where the repository reports data it had to ignore. */
fun interface AlertDiagnostics {
    fun warn(message: String)
}

class LogcatAlertDiagnostics @Inject constructor() : AlertDiagnostics {
    override fun warn(message: String) {
        Log.w("CirrusAlerts", message)
    }
}

data class AlertFeed(
    val alerts: List<WeatherAlert>,
    val fetchedAtEpochMillis: Long?,
    /** The source could not be read last time, so an empty list does not mean "no warnings". */
    val isUnavailable: Boolean,
)

/** Official warnings for Romania: Meteoalarm -> Room -> Flow. */
@Singleton
class AlertRepository @Inject constructor(
    private val api: MeteoalarmApi,
    private val dao: AlertFeedDao,
    private val codec: AlertPayloadCodec,
    private val countyLocator: CountyLocator,
    private val clock: Clock,
    private val diagnostics: AlertDiagnostics,
) {
    private val refreshLock = Mutex()

    /** Emits `null` until the first download attempt has finished. */
    fun observeFeed(): Flow<AlertFeed?> = dao.observe(ROMANIA).map { entity ->
        entity?.let {
            val alerts = codec.decode(it.payloadJson)
            AlertFeed(
                alerts = alerts.orEmpty(),
                fetchedAtEpochMillis = it.fetchedAtEpochMillis,
                isUnavailable = it.lastAttemptFailed || alerts == null,
            )
        }
    }

    /** Downloads the feed when it is stale. On failure the last known warnings are kept. */
    suspend fun refreshIfStale(force: Boolean = false) = refreshLock.withLock {
        val cached = dao.get(ROMANIA)
        val now = clock.millis()
        val isStale = AlertFreshness.needsRefresh(
            lastSuccessEpochMillis = cached?.fetchedAtEpochMillis,
            lastAttemptFailed = cached?.lastAttemptFailed ?: false,
            nowEpochMillis = now,
        )
        if (!force && !isStale) return@withLock

        val updated = try {
            val mapped = MeteoalarmMapper.map(api.getRomaniaWarnings(), countyLocator.countyNames.keys)
            if (mapped.unknownAreaCodes.isNotEmpty()) {
                diagnostics.warn("Ignored unknown area codes: ${mapped.unknownAreaCodes}")
            }
            if (mapped.unreadableIds.isNotEmpty()) {
                diagnostics.warn("Could not read warnings: ${mapped.unreadableIds}")
            }
            AlertFeedEntity(
                countryCode = ROMANIA,
                fetchedAtEpochMillis = now,
                lastAttemptFailed = mapped.unreadableIds.isNotEmpty(),
                payloadJson = codec.encode(mapped.alerts),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            diagnostics.warn("Warnings could not be downloaded: ${t.javaClass.simpleName}")
            cached?.copy(lastAttemptFailed = true) ?: AlertFeedEntity(
                countryCode = ROMANIA,
                fetchedAtEpochMillis = null,
                lastAttemptFailed = true,
                payloadJson = codec.encode(emptyList()),
            )
        }
        dao.upsert(updated)
    }

    private companion object {
        const val ROMANIA = "RO"
    }
}
