package io.github.chiciota.cirrus.ui.places

import io.github.chiciota.cirrus.data.local.FakeForecastDao
import io.github.chiciota.cirrus.data.local.FakePlaceDao
import io.github.chiciota.cirrus.data.local.ForecastPayloadCodec
import io.github.chiciota.cirrus.data.local.SettingsRepository
import io.github.chiciota.cirrus.data.local.SettingsRepositoryTest.InMemoryPreferencesDataStore
import io.github.chiciota.cirrus.data.local.entity.PlaceEntity
import io.github.chiciota.cirrus.data.location.CurrentLocationResolver
import io.github.chiciota.cirrus.data.location.LocationBackend
import io.github.chiciota.cirrus.data.location.LocationFix
import io.github.chiciota.cirrus.data.location.ReverseGeocodeResult
import io.github.chiciota.cirrus.data.location.ReverseGeocoderBackend
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoAirQualityApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoForecastApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoGeocodingApi
import io.github.chiciota.cirrus.data.repository.PlaceRepository
import io.github.chiciota.cirrus.data.repository.WeatherRepository
import io.github.chiciota.cirrus.domain.CountyLocator
import java.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

@OptIn(ExperimentalCoroutinesApi::class)
class PlacesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val placeDao = FakePlaceDao()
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
    fun undoBringsTheCityBackInTheSamePlace() = runTest(testDispatcher) {
        listOf("Bucharest", "Cluj-Napoca", "Constanta").forEachIndexed { index, name ->
            placeDao.upsert(place(id = index + 1L, name = name, sortOrder = index))
        }
        val before = placeDao.getPlaces()
        val viewModel = createViewModel()

        viewModel.deletePlace(2L)
        advanceUntilIdle()
        assertEquals(listOf(1L, 3L), placeDao.getPlaces().map { it.id })
        assertEquals("Cluj-Napoca", viewModel.removedPlace.value?.name)

        viewModel.undoDelete()
        advanceUntilIdle()
        assertEquals(before, placeDao.getPlaces())
        assertNull(viewModel.removedPlace.value)
    }

    @Test
    fun undoDoesNothingOnceTheMessageIsGone() = runTest(testDispatcher) {
        placeDao.upsert(place(id = 1L, name = "Bucharest", sortOrder = 0))
        val viewModel = createViewModel()

        viewModel.deletePlace(1L)
        advanceUntilIdle()
        viewModel.forgetRemovedPlace()
        viewModel.undoDelete()
        advanceUntilIdle()

        assertEquals(emptyList<PlaceEntity>(), placeDao.getPlaces())
    }

    private fun place(id: Long, name: String, sortOrder: Int) = PlaceEntity(
        id = id,
        name = name,
        latitude = 44.43,
        longitude = 26.1,
        countryCode = "RO",
        countyCode = "RO321",
        sortOrder = sortOrder,
    )

    private fun createViewModel(): PlacesViewModel {
        // No weather is needed here, so every service answers that it is down.
        val offline = Retrofit.Builder()
            .baseUrl("http://localhost/")
            .client(
                OkHttpClient.Builder().addInterceptor { chain ->
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(503)
                        .message("Service down")
                        .body("".toResponseBody())
                        .build()
                }.build(),
            )
            .build()
        return PlacesViewModel(
            placeRepository = PlaceRepository(placeDao, countyLocator),
            weatherRepository = WeatherRepository(
                forecastApi = offline.create(OpenMeteoForecastApi::class.java),
                airQualityApi = offline.create(OpenMeteoAirQualityApi::class.java),
                geocodingApi = offline.create(OpenMeteoGeocodingApi::class.java),
                forecastDao = FakeForecastDao(),
                codec = ForecastPayloadCodec(Json),
                clock = Clock.systemUTC(),
            ),
            settingsRepository = SettingsRepository(InMemoryPreferencesDataStore()),
            locationResolver = CurrentLocationResolver(
                locationBackend = object : LocationBackend {
                    override fun hasCoarseLocationPermission() = false
                    override fun isLocationEnabled() = false
                    override fun bestProvider() = "fused"
                    override suspend fun requestCurrentLocation(provider: String): LocationFix? = null
                    override fun getLastKnownLocation(): LocationFix? = null
                },
                geocoderBackend = object : ReverseGeocoderBackend {
                    override fun isPresent() = false
                    override suspend fun lookup(latitude: Double, longitude: Double): ReverseGeocodeResult? = null
                },
                countyLocator = countyLocator,
                clock = Clock.systemUTC(),
            ),
            clock = Clock.systemUTC(),
        )
    }
}
