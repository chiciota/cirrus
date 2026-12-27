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
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoMapper
import io.github.chiciota.cirrus.data.repository.PlaceRepository
import io.github.chiciota.cirrus.data.repository.WeatherRepository
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.domain.model.WeatherModel
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }
    // 2026-12-27T18:45:00Z == 2026-12-27T20:45+02:00 (matches real Bucharest Auto fixture)
    private val fixtureClock = Clock.fixed(Instant.parse("2026-12-27T18:45:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun startsInEmptyStateWhenNoCityIsSaved() = runTest(testDispatcher) {
        val viewModel = createViewModel(
            placeDao = FakePlaceDao(),
            forecastDao = FakeForecastDao(),
            forecastApi = FixtureForecastApi(json),
        )

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        assertEquals(HomeUiState.Empty, viewModel.uiState.value)
        job.cancel()
    }

    @Test
    fun loadsRealBucharestForecastAndShowsContentStateWithTwentyFourHoursAndTenDays() = runTest(testDispatcher) {
        val placeDao = FakePlaceDao().apply {
            upsert(bucharestEntity())
        }
        val viewModel = createViewModel(
            placeDao = placeDao,
            forecastDao = FakeForecastDao(),
            forecastApi = FixtureForecastApi(json),
        )

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        val state = viewModel.uiState.value as HomeUiState.Content
        assertEquals("Bucharest", state.place.name)
        assertEquals(24, state.hourly.size)
        assertTrue(state.hourly.first().isNow)
        // Daily forecast excludes yesterday (2026-12-26) and starts at today (2026-12-27) -> 10 days.
        assertEquals(10, state.daily.size)
        assertEquals("2026-12-27", state.daily.first().dateIso)
        assertTrue(state.daily.first().isToday)
        assertNull(state.activeAlert)
        assertFalse(state.isOffline)
        assertTrue(state.metrics.isNotEmpty())
        job.cancel()
    }

    @Test
    fun emitsErrorStateWhenOfflineWithoutCacheAndRecoversOnRetry() = runTest(testDispatcher) {
        val placeDao = FakePlaceDao().apply {
            upsert(bucharestEntity())
        }
        val forecastApi = FixtureForecastApi(json).apply {
            failWith = IOException("No internet")
        }
        val viewModel = createViewModel(
            placeDao = placeDao,
            forecastDao = FakeForecastDao(),
            forecastApi = forecastApi,
        )

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        assertEquals(HomeUiState.Error("Bucharest"), viewModel.uiState.value)

        // Come back online and retry
        forecastApi.failWith = null
        viewModel.refreshStaleForecasts(force = true)
        advanceUntilIdle()

        val content = viewModel.uiState.value as HomeUiState.Content
        assertFalse(content.isOffline)
        assertEquals("Bucharest", content.place.name)
        job.cancel()
    }

    @Test
    fun retainsCachedContentWithOfflineFlagWhenRefreshFailsLater() = runTest(testDispatcher) {
        val placeDao = FakePlaceDao().apply {
            upsert(bucharestEntity())
        }
        val forecastApi = FixtureForecastApi(json)
        val viewModel = createViewModel(
            placeDao = placeDao,
            forecastDao = FakeForecastDao(),
            forecastApi = forecastApi,
        )

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()
        assertFalse((viewModel.uiState.value as HomeUiState.Content).isOffline)

        // Go offline and force refresh -> cached data preserved + offline flag true
        forecastApi.failWith = IOException("Airplane mode")
        viewModel.refreshStaleForecasts(force = true)
        advanceUntilIdle()

        val offlineState = viewModel.uiState.value as HomeUiState.Content
        assertTrue(offlineState.isOffline)
        assertTrue(offlineState.updatedTimeLabel.matches(Regex("\\d{2}:\\d{2}")))
        job.cancel()
    }

    @Test
    fun mapperOmitsMetricCardsWithoutDataInsteadOfShowingZero() {
        val iconDto = decodeFixture<OpenMeteoForecastResponse>(json, "forecast_bucharest_icon.json")
        val iconForecast = OpenMeteoMapper.toDomainForecast(
            response = iconDto,
            placeId = 1L,
            model = WeatherModel.ICON,
            fetchedAtEpochMillis = fixtureClock.millis(),
        )
        val content = HomeUiMapper.mapToContent(
            place = SavedPlace(1L, "Bucharest", 44.43, 26.10, "RO"),
            forecast = iconForecast,
            nowEpochMillis = fixtureClock.millis(),
            displayZoneId = ZoneId.of("Europe/Bucharest"),
            isOffline = false,
            isRefreshing = false,
        )

        // Raw unsupplemented ICON has null UV, null visibility, and null air quality -> cards omitted!
        assertFalse(content.metrics.any { it is WeatherMetricItem.Uv })
        assertFalse(content.metrics.any { it is WeatherMetricItem.Visibility })
        assertFalse(content.metrics.any { it is WeatherMetricItem.AirQuality })
        assertTrue(content.metrics.any { it is WeatherMetricItem.Wind })
        assertTrue(content.metrics.any { it is WeatherMetricItem.Humidity })
        assertTrue(content.metrics.any { it is WeatherMetricItem.Pressure })
    }

    private fun createViewModel(
        placeDao: FakePlaceDao,
        forecastDao: FakeForecastDao,
        forecastApi: FixtureForecastApi,
    ): HomeViewModel {
        val weatherRepository = WeatherRepository(
            forecastApi = forecastApi,
            airQualityApi = FixtureAirQualityApi(json),
            geocodingApi = StubGeocodingApi(),
            forecastDao = forecastDao,
            codec = ForecastPayloadCodec(json),
            clock = fixtureClock,
        )
        return HomeViewModel(
            placeRepository = PlaceRepository(placeDao),
            weatherRepository = weatherRepository,
            clock = fixtureClock,
        )
    }

    private fun bucharestEntity() = PlaceEntity(
        id = 1L,
        name = "Bucharest",
        latitude = 44.43225,
        longitude = 26.10626,
        countryCode = "RO",
        countyCode = "RO321",
    )

    private class FakePlaceDao : PlaceDao {
        private val places = MutableStateFlow<List<PlaceEntity>>(emptyList())

        override fun observePlaces(): Flow<List<PlaceEntity>> = places
        override suspend fun getPlaces(): List<PlaceEntity> = places.value
        override suspend fun getById(placeId: Long): PlaceEntity? =
            places.value.firstOrNull { it.id == placeId }

        override suspend fun upsert(place: PlaceEntity): Long {
            val assigned = if (place.id == 0L) place.copy(id = (places.value.size + 1).toLong()) else place
            places.value = places.value.filterNot { it.id == assigned.id } + assigned
            return assigned.id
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

    private class FixtureForecastApi(private val json: Json) : OpenMeteoForecastApi {
        var failWith: Throwable? = null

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
            failWith?.let { throw it }
            return decodeFixture(json, "forecast_bucharest_auto.json")
        }

        override suspend fun getAutoSupplement(
            latitude: Double,
            longitude: Double,
            hourly: String,
            daily: String,
            pastDays: Int,
            forecastDays: Int,
            timezone: String,
        ): OpenMeteoForecastResponse = decodeFixture(json, "forecast_bucharest_auto.json")
    }

    private class FixtureAirQualityApi(private val json: Json) : OpenMeteoAirQualityApi {
        override suspend fun getAirQuality(
            latitude: Double,
            longitude: Double,
            timezone: String,
            forecastDays: Int,
            current: String,
            hourly: String,
        ): OpenMeteoAirQualityResponse = decodeFixture(json, "air_quality_bucharest.json")
    }

    private class StubGeocodingApi : OpenMeteoGeocodingApi {
        override suspend fun searchCities(
            query: String,
            count: Int,
            language: String,
            format: String,
        ): OpenMeteoGeocodingResponse = OpenMeteoGeocodingResponse()
    }

    companion object {
        private inline fun <reified T> decodeFixture(json: Json, fileName: String): T {
            val raw = requireNotNull(
                HomeViewModelTest::class.java.classLoader?.getResourceAsStream("fixtures/$fileName"),
            ) { "Missing fixture $fileName" }.bufferedReader().use { it.readText() }
            return json.decodeFromString(raw)
        }
    }
}
