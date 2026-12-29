package io.github.chiciota.cirrus.data.repository

import io.github.chiciota.cirrus.data.local.ForecastPayloadCodec
import io.github.chiciota.cirrus.data.local.dao.ForecastDao
import io.github.chiciota.cirrus.data.local.entity.ForecastEntity
import io.github.chiciota.cirrus.data.local.entity.ForecastMetadata
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoAirQualityApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoAirQualityResponse
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoForecastApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoForecastResponse
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoGeocodingApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoGeocodingResponse
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoParams
import io.github.chiciota.cirrus.domain.ForecastFreshness
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.domain.model.WeatherModel
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherRepositoryTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    private val bucharest = SavedPlace(
        id = 1L,
        name = "Bucharest",
        latitude = 44.432259,
        longitude = 26.106261,
        countryCode = "RO",
    )

    @Test
    fun roundsCoordinatesAndSupportsAllThreeModelsWithCorrectSupplementation() = runTest {
        val clock = MutableClock(1_798_394_400_000L)
        val forecastApi = FakeForecastApi(json)
        val airQualityApi = FakeAirQualityApi(json)
        val geocodingApi = FakeGeocodingApi(json)
        val dao = FakeForecastDao()
        val repository = WeatherRepository(
            forecastApi = forecastApi,
            airQualityApi = airQualityApi,
            geocodingApi = geocodingApi,
            forecastDao = dao,
            codec = ForecastPayloadCodec(json),
            clock = clock,
        )

        // 1. AUTO: no supplement call
        val autoResult = repository.refreshIfStale(bucharest, WeatherModel.AUTO)
        assertTrue(autoResult is WeatherRefreshResult.Updated)
        assertEquals(1, forecastApi.forecastCalls.size)
        assertEquals(0, forecastApi.supplementCalls.size)
        assertEquals(44.43, forecastApi.forecastCalls.last().latitude, 0.0)
        assertEquals(26.11, forecastApi.forecastCalls.last().longitude, 0.0)
        assertEquals(44.43, airQualityApi.calls.last().first, 0.0)
        assertEquals(26.11, airQualityApi.calls.last().second, 0.0)

        val storedAuto = requireNotNull(repository.observeForecast(bucharest.id).first())
        assertEquals(WeatherModel.AUTO, storedAuto.model)
        assertEquals(clock.millis(), storedAuto.fetchedAtEpochMillis)
        assertNotNull(storedAuto.airQuality)
        assertEquals(11, storedAuto.daily.size)

        // 2. ECMWF: requests uv_index supplement only
        val ecmwfResult = repository.refreshIfStale(bucharest, WeatherModel.ECMWF)
        assertTrue(ecmwfResult is WeatherRefreshResult.Updated)
        assertEquals(1, forecastApi.supplementCalls.size)
        assertEquals(OpenMeteoParams.SUPPLEMENT_HOURLY_ECMWF, forecastApi.supplementCalls.last().hourly)
        assertEquals(44.43, forecastApi.supplementCalls.last().latitude, 0.0)
        assertEquals(26.11, forecastApi.supplementCalls.last().longitude, 0.0)

        val storedEcmwf = requireNotNull(repository.observeForecast(bucharest.id).first())
        assertEquals(WeatherModel.ECMWF, storedEcmwf.model)
        assertEquals(11, storedEcmwf.daily.size)
        assertTrue(storedEcmwf.hourly.all { it.uvIndex != null && it.visibilityMeters != null })
        assertTrue(storedEcmwf.daily.all { it.uvIndexMax != null })

        // 3. ICON: requests uv_index,visibility supplement and keeps ICON's 9-day horizon
        val iconResult = repository.refreshIfStale(bucharest, WeatherModel.ICON)
        assertTrue(iconResult is WeatherRefreshResult.Updated)
        assertEquals(2, forecastApi.supplementCalls.size)
        assertEquals(OpenMeteoParams.SUPPLEMENT_HOURLY_ICON, forecastApi.supplementCalls.last().hourly)

        val storedIcon = requireNotNull(repository.observeForecast(bucharest.id).first())
        assertEquals(WeatherModel.ICON, storedIcon.model)
        assertEquals(9, storedIcon.daily.size)
        assertEquals(219, storedIcon.hourly.size)
        assertTrue(storedIcon.hourly.all { it.uvIndex != null && it.visibilityMeters != null })
        assertTrue(storedIcon.daily.all { it.uvIndexMax != null })
    }

    @Test
    fun respectsThirtyMinuteCacheAndRefreshesWhenStaleOrForced() = runTest {
        val clock = MutableClock(1_798_394_400_000L)
        val forecastApi = FakeForecastApi(json)
        val repository = WeatherRepository(
            forecastApi = forecastApi,
            airQualityApi = FakeAirQualityApi(json),
            geocodingApi = FakeGeocodingApi(json),
            forecastDao = FakeForecastDao(),
            codec = ForecastPayloadCodec(json),
            clock = clock,
        )

        assertTrue(repository.refreshIfStale(bucharest, WeatherModel.AUTO) is WeatherRefreshResult.Updated)
        assertEquals(1, forecastApi.forecastCalls.size)

        // 15 minutes later -> still fresh, no network request
        clock.advanceMillis(15L * 60L * 1_000L)
        assertEquals(
            WeatherRefreshResult.UpToDate,
            repository.refreshIfStale(bucharest, WeatherModel.AUTO),
        )
        assertEquals(1, forecastApi.forecastCalls.size)

        // Force refresh overrides cache freshness
        assertTrue(
            repository.refreshIfStale(bucharest, WeatherModel.AUTO, force = true) is WeatherRefreshResult.Updated,
        )
        assertEquals(2, forecastApi.forecastCalls.size)

        // 30 minutes later -> stale, fetches again
        clock.advanceMillis(ForecastFreshness.STALE_THRESHOLD_MILLIS)
        assertTrue(repository.refreshIfStale(bucharest, WeatherModel.AUTO) is WeatherRefreshResult.Updated)
        assertEquals(3, forecastApi.forecastCalls.size)
    }

    @Test
    fun offlineFailurePreservesExistingRoomCacheAndReportsNoCacheWhenEmpty() = runTest {
        val clock = MutableClock(1_798_394_400_000L)
        val forecastApi = FakeForecastApi(json)
        val repository = WeatherRepository(
            forecastApi = forecastApi,
            airQualityApi = FakeAirQualityApi(json),
            geocodingApi = FakeGeocodingApi(json),
            forecastDao = FakeForecastDao(),
            codec = ForecastPayloadCodec(json),
            clock = clock,
        )

        // Offline with empty cache
        forecastApi.failForecast = IOException("No internet")
        val emptyErr = repository.refreshIfStale(bucharest, WeatherModel.AUTO)
        assertTrue(emptyErr is WeatherRefreshResult.Error)
        assertFalse((emptyErr as WeatherRefreshResult.Error).hasCachedData)
        assertNull(repository.observeForecast(bucharest.id).first())

        // Come online and populate cache
        forecastApi.failForecast = null
        val updated = repository.refreshIfStale(bucharest, WeatherModel.AUTO)
        assertTrue(updated is WeatherRefreshResult.Updated)
        val cachedSnapshot = requireNotNull(repository.observeForecast(bucharest.id).first())

        // Go offline again after 45 minutes -> error reported, existing cached data intact
        clock.advanceMillis(45L * 60L * 1_000L)
        forecastApi.failForecast = IOException("Airplane mode")
        val staleErr = repository.refreshIfStale(bucharest, WeatherModel.AUTO)
        assertTrue(staleErr is WeatherRefreshResult.Error)
        assertTrue((staleErr as WeatherRefreshResult.Error).hasCachedData)
        assertEquals(cachedSnapshot, repository.observeForecast(bucharest.id).first())
    }

    @Test
    fun supplementOrAirQualityFailureDoesNotFailPrimaryForecast() = runTest {
        val clock = MutableClock(1_798_394_400_000L)
        val forecastApi = FakeForecastApi(json).apply {
            failSupplement = IOException("Supplement timeout")
        }
        val airQualityApi = FakeAirQualityApi(json).apply {
            failError = IOException("AQ unavailable")
        }
        val repository = WeatherRepository(
            forecastApi = forecastApi,
            airQualityApi = airQualityApi,
            geocodingApi = FakeGeocodingApi(json),
            forecastDao = FakeForecastDao(),
            codec = ForecastPayloadCodec(json),
            clock = clock,
        )

        val result = repository.refreshIfStale(bucharest, WeatherModel.ECMWF)
        assertTrue(result is WeatherRefreshResult.Updated)

        val stored = requireNotNull(repository.observeForecast(bucharest.id).first())
        assertEquals(WeatherModel.ECMWF, stored.model)
        assertNull(stored.airQuality)
        assertTrue(stored.hourly.all { it.uvIndex == null })
        assertTrue(stored.hourly.all { it.temperatureC != null })
    }

    @Test
    fun searchCitiesSkipsShortQueriesAndHandlesOfflineErrors() = runTest {
        val geocodingApi = FakeGeocodingApi(json)
        val repository = WeatherRepository(
            forecastApi = FakeForecastApi(json),
            airQualityApi = FakeAirQualityApi(json),
            geocodingApi = geocodingApi,
            forecastDao = FakeForecastDao(),
            codec = ForecastPayloadCodec(json),
            clock = MutableClock(0L),
        )

        val shortResult = repository.searchCities("a")
        assertTrue(shortResult.isSuccess)
        assertTrue(shortResult.getOrThrow().isEmpty())
        assertEquals(0, geocodingApi.queries.size)

        val found = repository.searchCities("  Bucharest  ")
        assertTrue(found.isSuccess)
        assertEquals(3, found.getOrThrow().size)
        assertEquals("Bucharest", geocodingApi.queries.last())

        val missing = repository.searchCities("ZzzzzNoSuchPlace")
        assertTrue(missing.isSuccess)
        assertTrue(missing.getOrThrow().isEmpty())

        geocodingApi.failError = IOException("Offline")
        val failed = repository.searchCities("Bucharest")
        assertTrue(failed.isFailure)
    }

    private class MutableClock(private var epochMillis: Long) : Clock() {
        fun advanceMillis(delta: Long) {
            epochMillis += delta
        }

        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = Instant.ofEpochMilli(epochMillis)
        override fun millis(): Long = epochMillis
    }

    private data class ForecastCall(val latitude: Double, val longitude: Double, val models: String?)
    private data class SupplementCall(val latitude: Double, val longitude: Double, val hourly: String)

    private class FakeForecastApi(private val json: Json) : OpenMeteoForecastApi {
        val forecastCalls = mutableListOf<ForecastCall>()
        val supplementCalls = mutableListOf<SupplementCall>()
        var failForecast: Throwable? = null
        var failSupplement: Throwable? = null

        override suspend fun getForecast(
            latitude: Double,
            longitude: Double,
            pastDays: Int,
            forecastDays: Int,
            timezone: String,
            current: String,
            hourly: String,
            daily: String,
            models: String?,
        ): OpenMeteoForecastResponse {
            forecastCalls += ForecastCall(latitude, longitude, models)
            failForecast?.let { throw it }
            val fixture = when (models) {
                "ecmwf_ifs" -> "forecast_bucharest_ecmwf.json"
                "icon_seamless" -> "forecast_bucharest_icon.json"
                else -> "forecast_bucharest_auto.json"
            }
            return decodeFixture(json, fixture)
        }

        override suspend fun getAutoSupplement(
            latitude: Double,
            longitude: Double,
            hourly: String,
            daily: String,
            pastDays: Int,
            forecastDays: Int,
            timezone: String,
        ): OpenMeteoForecastResponse {
            supplementCalls += SupplementCall(latitude, longitude, hourly)
            failSupplement?.let { throw it }
            return decodeFixture(json, "forecast_bucharest_auto.json")
        }
    }

    private class FakeAirQualityApi(private val json: Json) : OpenMeteoAirQualityApi {
        val calls = mutableListOf<Pair<Double, Double>>()
        var failError: Throwable? = null

        override suspend fun getAirQuality(
            latitude: Double,
            longitude: Double,
            timezone: String,
            forecastDays: Int,
            current: String,
            hourly: String,
        ): OpenMeteoAirQualityResponse {
            calls += latitude to longitude
            failError?.let { throw it }
            return decodeFixture(json, "air_quality_bucharest.json")
        }
    }

    private class FakeGeocodingApi(private val json: Json) : OpenMeteoGeocodingApi {
        val queries = mutableListOf<String>()
        var failError: Throwable? = null

        override suspend fun searchCities(
            query: String,
            count: Int,
            language: String,
            format: String,
        ): OpenMeteoGeocodingResponse {
            queries += query
            failError?.let { throw it }
            val fixture = if (query.equals("Bucharest", ignoreCase = true)) {
                "geocoding_bucharest.json"
            } else {
                "geocoding_empty.json"
            }
            return decodeFixture(json, fixture)
        }
    }

    private class FakeForecastDao : ForecastDao {
        private val store = MutableStateFlow<Map<Long, ForecastEntity>>(emptyMap())

        override fun observeForecast(placeId: Long): Flow<ForecastEntity?> =
            store.map { it[placeId] }

        override fun observeAllForecasts(): Flow<List<ForecastEntity>> =
            store.map { it.values.toList() }

        override fun observeMetadata(): Flow<List<ForecastMetadata>> = store.map { forecasts ->
            forecasts.values.map { ForecastMetadata(it.placeId, it.model, it.fetchedAtEpochMillis) }
        }

        override suspend fun getMetadata(placeId: Long): ForecastMetadata? =
            store.value[placeId]?.let {
                ForecastMetadata(
                    placeId = it.placeId,
                    model = it.model,
                    fetchedAtEpochMillis = it.fetchedAtEpochMillis,
                )
            }

        override suspend fun upsert(forecast: ForecastEntity) {
            store.value = store.value + (forecast.placeId to forecast)
        }

        override suspend fun deleteForPlace(placeId: Long) {
            store.value = store.value - placeId
        }
    }

    companion object {
        private inline fun <reified T> decodeFixture(json: Json, fileName: String): T {
            val raw = requireNotNull(
                WeatherRepositoryTest::class.java.classLoader?.getResourceAsStream("fixtures/$fileName"),
            ) { "Missing fixture $fileName" }.bufferedReader().use { it.readText() }
            return json.decodeFromString(raw)
        }
    }
}
