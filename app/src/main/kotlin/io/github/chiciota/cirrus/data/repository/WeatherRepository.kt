package io.github.chiciota.cirrus.data.repository

import io.github.chiciota.cirrus.data.local.ForecastPayloadCodec
import io.github.chiciota.cirrus.data.local.dao.ForecastDao
import io.github.chiciota.cirrus.data.local.entity.ForecastMetadata
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoAirQualityApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoForecastApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoGeocodingApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoMapper
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoParams
import io.github.chiciota.cirrus.data.remote.openmeteo.toOpenMeteoModelParam
import io.github.chiciota.cirrus.domain.CoordinateRounding
import io.github.chiciota.cirrus.domain.ForecastFreshness
import io.github.chiciota.cirrus.domain.ForecastSupplement
import io.github.chiciota.cirrus.domain.ForecastSupplementer
import io.github.chiciota.cirrus.domain.model.AirQuality
import io.github.chiciota.cirrus.domain.model.GeocodingPlace
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.model.WeatherModel
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

sealed interface WeatherRefreshResult {
    data object UpToDate : WeatherRefreshResult
    data class Updated(val forecast: WeatherForecast) : WeatherRefreshResult
    data class Error(val cause: Throwable, val hasCachedData: Boolean) : WeatherRefreshResult
}

@Singleton
class WeatherRepository @Inject constructor(
    private val forecastApi: OpenMeteoForecastApi,
    private val airQualityApi: OpenMeteoAirQualityApi,
    private val geocodingApi: OpenMeteoGeocodingApi,
    private val forecastDao: ForecastDao,
    private val codec: ForecastPayloadCodec,
    private val clock: Clock,
) {
    fun observeForecast(placeId: Long): Flow<WeatherForecast?> =
        forecastDao.observeForecast(placeId).map { entity -> entity?.let(codec::toDomain) }

    fun observeAllForecasts(): Flow<List<WeatherForecast>> =
        forecastDao.observeAllForecasts().map { entities -> entities.mapNotNull(codec::toDomain) }

    fun observeForecastVersions(): Flow<List<ForecastMetadata>> = forecastDao.observeMetadata()

    /**
     * Refreshes the cached forecast for [place] on app open if it is missing, uses another
     * [WeatherModel], or is at least 30 minutes old (or when [force] is true).
     *
     * On network failure, any previously cached forecast in Room is preserved untouched.
     */
    suspend fun refreshIfStale(
        place: SavedPlace,
        model: WeatherModel,
        force: Boolean = false,
    ): WeatherRefreshResult {
        val nowMillis = clock.millis()
        val metadata = forecastDao.getMetadata(place.id)
        val cachedModel = metadata?.model?.let { name ->
            WeatherModel.entries.firstOrNull { it.name == name }
        }

        if (!force && !ForecastFreshness.needsRefresh(
                cachedFetchedAtEpochMillis = metadata?.fetchedAtEpochMillis,
                cachedModel = cachedModel,
                requestedModel = model,
                nowEpochMillis = nowMillis,
            )
        ) {
            return WeatherRefreshResult.UpToDate
        }

        val (roundedLat, roundedLon) = CoordinateRounding.roundPair(
            latitude = place.latitude,
            longitude = place.longitude,
        )

        return try {
            val forecast = fetchAndMerge(
                placeId = place.id,
                latitude = roundedLat,
                longitude = roundedLon,
                model = model,
                fetchedAtEpochMillis = nowMillis,
            )
            forecastDao.upsert(codec.toEntity(forecast))
            WeatherRefreshResult.Updated(forecast)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            WeatherRefreshResult.Error(
                cause = t,
                hasCachedData = metadata != null,
            )
        }
    }

    suspend fun searchCities(
        query: String,
        language: String = "en",
    ): Result<List<GeocodingPlace>> {
        val trimmed = query.trim()
        if (trimmed.length < MIN_SEARCH_QUERY_LENGTH) {
            return Result.success(emptyList())
        }
        return try {
            val response = geocodingApi.searchCities(
                query = trimmed,
                language = language,
            )
            Result.success(OpenMeteoMapper.toDomainGeocodingPlaces(response))
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private suspend fun fetchAndMerge(
        placeId: Long,
        latitude: Double,
        longitude: Double,
        model: WeatherModel,
        fetchedAtEpochMillis: Long,
    ): WeatherForecast = coroutineScope {
        val primaryDeferred = async {
            forecastApi.getForecast(
                latitude = latitude,
                longitude = longitude,
                models = model.toOpenMeteoModelParam(),
            )
        }

        val supplementDeferred = async {
            fetchSupplementOrNull(latitude, longitude, model)
        }

        val airQualityDeferred = async {
            fetchAirQualityOrNull(latitude, longitude)
        }

        val primaryResponse = primaryDeferred.await()
        val baseForecast = OpenMeteoMapper.toDomainForecast(
            response = primaryResponse,
            placeId = placeId,
            model = model,
            fetchedAtEpochMillis = fetchedAtEpochMillis,
        )
        val mergedForecast = ForecastSupplementer.merge(
            primary = baseForecast,
            supplement = supplementDeferred.await(),
        )
        mergedForecast.copy(airQuality = airQualityDeferred.await())
    }

    private suspend fun fetchSupplementOrNull(
        latitude: Double,
        longitude: Double,
        model: WeatherModel,
    ): ForecastSupplement? {
        val hourlyFields = when (model) {
            WeatherModel.AUTO -> return null
            WeatherModel.ECMWF -> OpenMeteoParams.SUPPLEMENT_HOURLY_ECMWF
            WeatherModel.ICON -> OpenMeteoParams.SUPPLEMENT_HOURLY_ICON
        }
        return try {
            val response = forecastApi.getAutoSupplement(
                latitude = latitude,
                longitude = longitude,
                hourly = hourlyFields,
            )
            OpenMeteoMapper.toForecastSupplement(response)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        }
    }

    private suspend fun fetchAirQualityOrNull(
        latitude: Double,
        longitude: Double,
    ): AirQuality? = try {
        val response = airQualityApi.getAirQuality(
            latitude = latitude,
            longitude = longitude,
        )
        OpenMeteoMapper.toDomainAirQuality(response)
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Throwable) {
        null
    }

    private companion object {
        const val MIN_SEARCH_QUERY_LENGTH = 2
    }
}
