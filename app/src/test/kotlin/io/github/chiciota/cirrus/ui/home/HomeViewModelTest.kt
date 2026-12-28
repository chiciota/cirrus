package io.github.chiciota.cirrus.ui.home

import io.github.chiciota.cirrus.data.local.AlertPayloadCodec
import io.github.chiciota.cirrus.data.local.ForecastPayloadCodec
import io.github.chiciota.cirrus.data.local.SettingsRepository
import io.github.chiciota.cirrus.data.local.SettingsRepositoryTest.InMemoryPreferencesDataStore
import io.github.chiciota.cirrus.data.local.dao.ForecastDao
import io.github.chiciota.cirrus.data.local.dao.PlaceDao
import io.github.chiciota.cirrus.data.local.entity.ForecastEntity
import io.github.chiciota.cirrus.data.local.entity.ForecastMetadata
import io.github.chiciota.cirrus.data.local.entity.PlaceEntity
import io.github.chiciota.cirrus.data.location.CurrentLocationResolver
import io.github.chiciota.cirrus.data.location.LocationBackend
import io.github.chiciota.cirrus.data.location.LocationFix
import io.github.chiciota.cirrus.data.location.ReverseGeocodeResult
import io.github.chiciota.cirrus.data.location.ReverseGeocoderBackend
import io.github.chiciota.cirrus.data.remote.meteoalarm.FakeMeteoalarmApi
import io.github.chiciota.cirrus.data.remote.meteoalarm.InMemoryAlertFeedDao
import io.github.chiciota.cirrus.data.remote.meteoalarm.MeteoalarmFeedDto
import io.github.chiciota.cirrus.data.remote.meteoalarm.romaniaArchive
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoAirQualityApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoAirQualityResponse
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoForecastApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoForecastResponse
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoGeocodingApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoGeocodingResponse
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoMapper
import io.github.chiciota.cirrus.data.repository.AlertRepository
import io.github.chiciota.cirrus.data.repository.PlaceRepository
import io.github.chiciota.cirrus.data.repository.WeatherRepository
import io.github.chiciota.cirrus.domain.CountyLocator
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.domain.model.WeatherModel
import io.github.chiciota.cirrus.ui.places.LocationErrorKind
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
import org.junit.Assert.assertNotNull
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
    private val fixtureClock = Clock.fixed(Instant.parse("2026-12-27T18:45:00Z"), ZoneOffset.UTC)
    private val countyLocator = CountyLocator.default()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun startsWithEmptyPagesWhenNoCityIsSaved() = runTest(testDispatcher) {
        val viewModel = createViewModel(
            placeDao = FakePlaceDao(),
            forecastDao = FakeForecastDao(),
            forecastApi = FixtureForecastApi(json),
        )

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.screenState.collect()
        }
        advanceUntilIdle()

        assertTrue(viewModel.screenState.value.pages.isEmpty())
        job.cancel()
    }

    @Test
    fun loadsRealBucharestForecastAndPopulatesTwentyFourHoursAndTenDays() = runTest(testDispatcher) {
        val placeDao = FakePlaceDao().apply { upsert(bucharestEntity()) }
        val viewModel = createViewModel(
            placeDao = placeDao,
            forecastDao = FakeForecastDao(),
            forecastApi = FixtureForecastApi(json),
        )

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.screenState.collect()
        }
        advanceUntilIdle()

        val page = viewModel.screenState.value.pages.single() as PlaceWeatherPage.Ready
        val content = page.content
        assertEquals("Bucharest", content.place.name)
        assertEquals(24, content.hourly.size)
        assertTrue(content.hourly.first().isNow)
        assertEquals(10, content.daily.size)
        assertEquals("2026-12-27", content.daily.first().dateIso)
        assertTrue(content.daily.first().isToday)
        assertTrue(content.alerts.items.isEmpty())
        assertFalse(content.alerts.isUnavailable)
        assertNotNull(content.alerts.lastCheckedEpochSeconds)
        assertFalse(content.isOffline)
        assertTrue(content.metrics.isNotEmpty())
        job.cancel()
    }

    @Test
    fun silentWarningSourceIsReportedAndClearedByThePullToRefresh() = runTest(testDispatcher) {
        val alertsApi = FakeMeteoalarmApi { throw IOException("Service down") }
        val viewModel = createViewModel(
            placeDao = FakePlaceDao().apply { upsert(bucharestEntity()) },
            forecastDao = FakeForecastDao(),
            forecastApi = FixtureForecastApi(json),
            alertsApi = alertsApi,
        )
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.screenState.collect()
        }
        advanceUntilIdle()

        val silent = (viewModel.screenState.value.pages.single() as PlaceWeatherPage.Ready).content
        assertTrue(silent.alerts.isUnavailable)
        assertFalse(silent.isOffline)
        assertFalse(silent.isRefreshing)

        alertsApi.reply = { decemberWarnings() }
        viewModel.refreshPlace(placeId = 1L, force = true)
        advanceUntilIdle()

        val alerts = (viewModel.screenState.value.pages.single() as PlaceWeatherPage.Ready).content.alerts
        assertFalse(alerts.isUnavailable)
        assertEquals("București", alerts.countyName)
        assertTrue(alerts.items.single().isInForce)
        job.cancel()
    }

    @Test
    fun placesOutsideRomaniaNeverAskForWarnings() = runTest(testDispatcher) {
        val alertsApi = FakeMeteoalarmApi { throw IOException("Service down") }
        val placeDao = FakePlaceDao().apply {
            upsert(bucharestEntity().copy(name = "Vienna", countryCode = "AT", countyCode = null))
        }
        val viewModel = createViewModel(placeDao, FakeForecastDao(), FixtureForecastApi(json), alertsApi = alertsApi)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.screenState.collect()
        }
        advanceUntilIdle()

        val alerts = (viewModel.screenState.value.pages.single() as PlaceWeatherPage.Ready).content.alerts
        assertEquals(0, alertsApi.calls)
        assertFalse(alerts.isUnavailable)

        placeDao.upsert(bucharestEntity().copy(id = 2L))
        advanceUntilIdle()
        assertEquals(1, alertsApi.calls)
        job.cancel()
    }

    @Test
    fun comingBackToTheAppRetriesAFailedDownload() = runTest(testDispatcher) {
        val alertsApi = FakeMeteoalarmApi { throw IOException("Service down") }
        val viewModel = createViewModel(
            placeDao = FakePlaceDao().apply { upsert(bucharestEntity()) },
            forecastDao = FakeForecastDao(),
            forecastApi = FixtureForecastApi(json),
            alertsApi = alertsApi,
        )

        viewModel.onAppForeground()
        advanceUntilIdle()
        assertEquals(1, alertsApi.calls)

        alertsApi.reply = { MeteoalarmFeedDto(emptyList()) }
        viewModel.onAppForeground()
        advanceUntilIdle()
        assertEquals(2, alertsApi.calls)

        viewModel.onAppForeground()
        advanceUntilIdle()
        assertEquals(2, alertsApi.calls)
    }

    @Test
    fun emitsErrorPageWhenOfflineWithoutCacheAndRecoversOnRetry() = runTest(testDispatcher) {
        val placeDao = FakePlaceDao().apply { upsert(bucharestEntity()) }
        val forecastApi = FixtureForecastApi(json).apply {
            failWith = IOException("No internet")
        }
        val viewModel = createViewModel(
            placeDao = placeDao,
            forecastDao = FakeForecastDao(),
            forecastApi = forecastApi,
        )

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.screenState.collect()
        }
        advanceUntilIdle()

        assertTrue(viewModel.screenState.value.pages.single() is PlaceWeatherPage.Error)

        forecastApi.failWith = null
        viewModel.refreshPlace(placeId = 1L, force = true)
        advanceUntilIdle()

        val page = viewModel.screenState.value.pages.single() as PlaceWeatherPage.Ready
        assertFalse(page.content.isOffline)
        assertEquals("Bucharest", page.content.place.name)
        job.cancel()
    }

    @Test
    fun retainsCachedContentWithOfflineFlagWhenRefreshFailsLater() = runTest(testDispatcher) {
        val placeDao = FakePlaceDao().apply { upsert(bucharestEntity()) }
        val forecastApi = FixtureForecastApi(json)
        val viewModel = createViewModel(
            placeDao = placeDao,
            forecastDao = FakeForecastDao(),
            forecastApi = forecastApi,
        )

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.screenState.collect()
        }
        advanceUntilIdle()

        forecastApi.failWith = IOException("Airplane mode")
        viewModel.refreshPlace(placeId = 1L, force = true)
        advanceUntilIdle()

        val offlinePage = viewModel.screenState.value.pages.single() as PlaceWeatherPage.Ready
        assertTrue(offlinePage.content.isOffline)
        assertTrue(offlinePage.content.updatedTimeLabel.matches(Regex("\\d{2}:\\d{2}")))
        job.cancel()
    }

    @Test
    fun locationPermissionDeniedKeepsLastSavedCityAndExposesNotice() = runTest(testDispatcher) {
        val placeDao = FakePlaceDao().apply { upsert(bucharestEntity()) }
        val viewModel = createViewModel(
            placeDao = placeDao,
            forecastDao = FakeForecastDao(),
            forecastApi = FixtureForecastApi(json),
            hasLocationPermission = false,
        )

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.screenState.collect()
        }
        advanceUntilIdle()

        viewModel.requestCurrentLocation(fallbackName = "Current location")
        advanceUntilIdle()

        val state = viewModel.screenState.value
        assertEquals(LocationErrorKind.PERMISSION_DENIED, state.locationNotice)
        assertEquals(1, state.pages.size)
        assertEquals("Bucharest", state.pages.single().place.name)
        job.cancel()
    }

    @Test
    fun addFavoriteEnrichesSearchedRomanianCityWithOfflineCountyCode() = runTest(testDispatcher) {
        val placeDao = FakePlaceDao()
        val placeRepository = PlaceRepository(placeDao, countyLocator)

        val id = placeRepository.addFavorite(
            name = "Voluntari",
            latitude = 44.4925,
            longitude = 26.1914,
            countryCode = "RO",
        )
        val saved = requireNotNull(placeRepository.getById(id))
        assertEquals("RO322", saved.countyCode)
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
        hasLocationPermission: Boolean = true,
        alertsApi: FakeMeteoalarmApi = FakeMeteoalarmApi(),
    ): HomeViewModel {
        val settingsRepository = SettingsRepository(InMemoryPreferencesDataStore())
        val weatherRepository = WeatherRepository(
            forecastApi = forecastApi,
            airQualityApi = FixtureAirQualityApi(json),
            geocodingApi = StubGeocodingApi(),
            forecastDao = forecastDao,
            codec = ForecastPayloadCodec(json),
            clock = fixtureClock,
        )
        val locationResolver = CurrentLocationResolver(
            locationBackend = object : LocationBackend {
                override fun hasCoarseLocationPermission(): Boolean = hasLocationPermission
                override fun isLocationEnabled(): Boolean = true
                override fun bestProvider(): String = "fused"
                override suspend fun requestCurrentLocation(provider: String): LocationFix? = null
                override fun getLastKnownLocation(): LocationFix? = null
            },
            geocoderBackend = object : ReverseGeocoderBackend {
                override fun isPresent(): Boolean = false
                override suspend fun lookup(latitude: Double, longitude: Double): ReverseGeocodeResult? = null
            },
            countyLocator = countyLocator,
            clock = fixtureClock,
        )
        return HomeViewModel(
            placeRepository = PlaceRepository(placeDao, countyLocator),
            weatherRepository = weatherRepository,
            alertRepository = AlertRepository(
                api = alertsApi,
                dao = InMemoryAlertFeedDao(),
                codec = AlertPayloadCodec(json),
                countyLocator = countyLocator,
                clock = fixtureClock,
                diagnostics = {},
            ),
            countyLocator = countyLocator,
            settingsRepository = settingsRepository,
            locationResolver = locationResolver,
            clock = fixtureClock,
        )
    }

    /** The real red heat warning of July 2025 moved to the date of the forecast fixture. */
    private fun decemberWarnings(): MeteoalarmFeedDto {
        val archive = romaniaArchive("meteoalarm_romania_archive_20250725.xml")
        val red = archive.warnings.single { it.alert.info.single().severity == "Extreme" }
        val moved = red.alert.copy(
            info = red.alert.info.map {
                it.copy(onset = "2026-12-27T07:00:00+00:00", expires = "2026-12-28T07:00:00+00:00")
            },
        )
        return MeteoalarmFeedDto(listOf(red.copy(alert = moved)))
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

        override suspend fun getCurrentLocationPlace(): PlaceEntity? =
            places.value.firstOrNull { it.isCurrentLocation }

        override suspend fun upsert(place: PlaceEntity): Long {
            val assigned = if (place.id == 0L) place.copy(id = (places.value.size + 1).toLong()) else place
            places.value = (places.value.filterNot { it.id == assigned.id } + assigned)
                .sortedBy { it.sortOrder }
            return assigned.id
        }

        override suspend fun updateSortOrder(placeId: Long, sortOrder: Int) {
            places.value = places.value.map {
                if (it.id == placeId) it.copy(sortOrder = sortOrder) else it
            }.sortedBy { it.sortOrder }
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
