package io.github.chiciota.cirrus.ui.home

import io.github.chiciota.cirrus.data.local.ForecastPayloadCodec
import io.github.chiciota.cirrus.data.local.dao.ForecastDao
import io.github.chiciota.cirrus.data.local.dao.PlaceDao
import io.github.chiciota.cirrus.data.local.entity.ForecastEntity
import io.github.chiciota.cirrus.data.local.entity.ForecastMetadata
import io.github.chiciota.cirrus.data.local.entity.PlaceEntity
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoAirQualityApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoAirQualityResponse
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoForecastApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoForecastResponse
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoGeocodingApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoGeocodingResponse
import io.github.chiciota.cirrus.data.repository.PlaceRepository
import io.github.chiciota.cirrus.data.repository.WeatherRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun emitsSavedPlacesAndRefreshesStalePlaceOnOpen() = runTest(testDispatcher) {
        val fakePlaceDao = FakePlaceDao()
        fakePlaceDao.upsert(
            PlaceEntity(
                id = 1L,
                name = "Bucharest",
                latitude = 44.43225,
                longitude = 26.10626,
                countryCode = "RO",
                countyCode = "RO321",
            ),
        )
        val fakeForecastDao = FakeForecastDao()
        val stubForecastApi = CountingForecastApi()
        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            explicitNulls = false
        }
        val weatherRepository = WeatherRepository(
            forecastApi = stubForecastApi,
            airQualityApi = StubAirQualityApi(),
            geocodingApi = StubGeocodingApi(),
            forecastDao = fakeForecastDao,
            codec = ForecastPayloadCodec(json),
            clock = Clock.fixed(Instant.ofEpochMilli(1_798_394_400_000L), ZoneOffset.UTC),
        )

        val viewModel = HomeViewModel(
            placeRepository = PlaceRepository(fakePlaceDao),
            weatherRepository = weatherRepository,
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.savedPlaces.size)
        assertEquals("Bucharest", viewModel.uiState.value.savedPlaces.first().name)
        assertEquals(1, stubForecastApi.callCount)
        collectJob.cancel()
    }

    private class FakePlaceDao : PlaceDao {
        private val places = MutableStateFlow<List<PlaceEntity>>(emptyList())

        override fun observePlaces(): Flow<List<PlaceEntity>> = places
        override suspend fun getPlaces(): List<PlaceEntity> = places.value
        override suspend fun getById(placeId: Long): PlaceEntity? =
            places.value.firstOrNull { it.id == placeId }

        override suspend fun upsert(place: PlaceEntity): Long {
            places.value = places.value.filterNot { it.id == place.id } + place
            return place.id
        }

        override suspend fun deleteById(placeId: Long) {
            places.value = places.value.filterNot { it.id == placeId }
        }
    }

    private class FakeForecastDao : ForecastDao {
        private val store = MutableStateFlow<Map<Long, ForecastEntity>>(emptyMap())

        override fun observeForecast(placeId: Long): Flow<ForecastEntity?> =
            store.map { it[placeId] }

        override fun observeAllForecasts(): Flow<List<ForecastEntity>> =
            store.map { it.values.toList() }

        override suspend fun getMetadata(placeId: Long): ForecastMetadata? =
            store.value[placeId]?.let {
                ForecastMetadata(it.placeId, it.model, it.fetchedAtEpochMillis)
            }

        override suspend fun upsert(forecast: ForecastEntity) {
            store.value = store.value + (forecast.placeId to forecast)
        }

        override suspend fun deleteForPlace(placeId: Long) {
            store.value = store.value - placeId
        }
    }

    private class CountingForecastApi : OpenMeteoForecastApi {
        var callCount = 0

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
            callCount++
            return OpenMeteoForecastResponse(timezone = "Europe/Bucharest", utcOffsetSeconds = 7_200)
        }

        override suspend fun getAutoSupplement(
            latitude: Double,
            longitude: Double,
            hourly: String,
            daily: String,
            pastDays: Int,
            forecastDays: Int,
            timezone: String,
        ): OpenMeteoForecastResponse = OpenMeteoForecastResponse()
    }

    private class StubAirQualityApi : OpenMeteoAirQualityApi {
        override suspend fun getAirQuality(
            latitude: Double,
            longitude: Double,
            timezone: String,
            forecastDays: Int,
            current: String,
            hourly: String,
        ): OpenMeteoAirQualityResponse = OpenMeteoAirQualityResponse()
    }

    private class StubGeocodingApi : OpenMeteoGeocodingApi {
        override suspend fun searchCities(
            query: String,
            count: Int,
            language: String,
            format: String,
        ): OpenMeteoGeocodingResponse = OpenMeteoGeocodingResponse()
    }
}
