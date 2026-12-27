package io.github.chiciota.cirrus.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chiciota.cirrus.data.repository.PlaceRepository
import io.github.chiciota.cirrus.data.repository.WeatherRefreshResult
import io.github.chiciota.cirrus.data.repository.WeatherRepository
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.domain.model.WeatherModel
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val placeRepository: PlaceRepository,
    private val weatherRepository: WeatherRepository,
    private val clock: Clock,
) : ViewModel() {

    private data class RefreshStatus(
        val isRefreshing: Boolean = false,
        val lastError: Boolean = false,
    )

    private val refreshStatus = MutableStateFlow(RefreshStatus())

    val uiState: StateFlow<HomeUiState> = combine(
        placeRepository.observePlaces(),
        weatherRepository.observeAllForecasts(),
        refreshStatus,
    ) { places, forecasts, status ->
        val primaryPlace = places.firstOrNull() ?: return@combine HomeUiState.Empty
        val forecast = forecasts.firstOrNull { it.placeId == primaryPlace.id }

        when {
            forecast != null -> HomeUiMapper.mapToContent(
                place = primaryPlace,
                forecast = forecast,
                nowEpochMillis = clock.millis(),
                displayZoneId = ZoneId.systemDefault(),
                isOffline = status.lastError,
                isRefreshing = status.isRefreshing,
            )

            status.lastError && !status.isRefreshing -> HomeUiState.Error(
                cityName = primaryPlace.name,
            )

            else -> HomeUiState.Loading(
                cityName = primaryPlace.name,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState.Empty,
    )

    init {
        refreshStaleForecasts(force = false)
    }

    fun refreshStaleForecasts(
        model: WeatherModel = WeatherModel.AUTO,
        force: Boolean = false,
    ) {
        viewModelScope.launch {
            val places = placeRepository.getPlaces()
            if (places.isEmpty()) return@launch

            refreshStatus.value = refreshStatus.value.copy(isRefreshing = true)
            var anyFailed = false
            for (place in places) {
                val result = weatherRepository.refreshIfStale(
                    place = place,
                    model = model,
                    force = force,
                )
                if (result is WeatherRefreshResult.Error) {
                    anyFailed = true
                }
            }
            refreshStatus.value = RefreshStatus(
                isRefreshing = false,
                lastError = anyFailed,
            )
        }
    }

    fun addDefaultPlace() {
        viewModelScope.launch {
            if (placeRepository.getPlaces().isNotEmpty()) return@launch
            placeRepository.upsert(
                SavedPlace(
                    name = DEFAULT_PREVIEW_CITY_NAME,
                    latitude = DEFAULT_PREVIEW_LAT,
                    longitude = DEFAULT_PREVIEW_LON,
                    countryCode = DEFAULT_PREVIEW_COUNTRY,
                    countyCode = DEFAULT_PREVIEW_COUNTY,
                    sortOrder = 0,
                ),
            )
            refreshStaleForecasts(force = true)
        }
    }

    private companion object {
        const val DEFAULT_PREVIEW_CITY_NAME = "Bucharest"
        const val DEFAULT_PREVIEW_LAT = 44.43225
        const val DEFAULT_PREVIEW_LON = 26.10626
        const val DEFAULT_PREVIEW_COUNTRY = "RO"
        const val DEFAULT_PREVIEW_COUNTY = "RO321"
    }
}
