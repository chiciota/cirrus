package io.github.chiciota.cirrus.ui.home

import io.github.chiciota.cirrus.data.local.dao.PlaceDao
import io.github.chiciota.cirrus.data.local.entity.PlaceEntity
import io.github.chiciota.cirrus.data.repository.PlaceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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
    fun emitsSavedPlacesFromRepository() = runTest(testDispatcher) {
        val fakeDao = FakePlaceDao()
        val viewModel = HomeViewModel(PlaceRepository(fakeDao))

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        assertEquals(0, viewModel.uiState.value.savedPlaces.size)

        fakeDao.upsert(
            PlaceEntity(
                id = 1L,
                name = "Bucharest",
                latitude = 44.43,
                longitude = 26.10,
                countryCode = "RO",
                countyCode = "RO321",
            ),
        )
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.savedPlaces.size)
        assertEquals("Bucharest", viewModel.uiState.value.savedPlaces.first().name)
        collectJob.cancel()
    }

    private class FakePlaceDao : PlaceDao {
        private val places = MutableStateFlow<List<PlaceEntity>>(emptyList())

        override fun observePlaces(): Flow<List<PlaceEntity>> = places

        override suspend fun upsert(place: PlaceEntity): Long {
            places.value = places.value.filterNot { it.id == place.id } + place
            return place.id
        }
    }
}
