package io.github.chiciota.cirrus.ui.places

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chiciota.cirrus.data.local.SettingsRepository
import io.github.chiciota.cirrus.data.location.CurrentLocationResolver
import io.github.chiciota.cirrus.data.location.LocationLookupResult
import io.github.chiciota.cirrus.data.repository.PlaceRepository
import io.github.chiciota.cirrus.data.repository.WeatherRepository
import io.github.chiciota.cirrus.domain.WeatherAtmosphereClassifier
import io.github.chiciota.cirrus.domain.model.AppSettings
import io.github.chiciota.cirrus.domain.model.GeocodingPlace
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.domain.model.WeatherAtmosphere
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LocationErrorKind {
    PERMISSION_DENIED,
    LOCATION_DISABLED,
    UNAVAILABLE,
}

data class SavedPlacePreview(
    val place: SavedPlace,
    val currentTemperatureC: Double?,
    val weatherCode: Int?,
    val isDay: Boolean,
    /** The sky over the city right now; null before its first forecast. */
    val atmosphere: WeatherAtmosphere? = null,
)

data class PlacesUiState(
    val isLoaded: Boolean = false,
    val query: String = "",
    val isSearching: Boolean = false,
    val searchError: Boolean = false,
    val searchResults: List<GeocodingPlace> = emptyList(),
    val savedPlaces: List<SavedPlacePreview> = emptyList(),
    val isLocating: Boolean = false,
    val locationError: LocationErrorKind? = null,
    val settings: AppSettings = AppSettings(),
)

@HiltViewModel
class PlacesViewModel @Inject constructor(
    private val placeRepository: PlaceRepository,
    private val weatherRepository: WeatherRepository,
    private val settingsRepository: SettingsRepository,
    private val locationResolver: CurrentLocationResolver,
    private val clock: Clock,
) : ViewModel() {

    private data class SearchState(
        val query: String = "",
        val isSearching: Boolean = false,
        val searchError: Boolean = false,
        val results: List<GeocodingPlace> = emptyList(),
    )

    private data class LocationState(
        val isLocating: Boolean = false,
        val error: LocationErrorKind? = null,
    )

    private val searchState = MutableStateFlow(SearchState())
    private val locationState = MutableStateFlow(LocationState())
    private var searchJob: Job? = null
    private val lastRemoved = MutableStateFlow<SavedPlace?>(null)

    /** Can still be brought back with [undoDelete]. */
    val removedPlace: StateFlow<SavedPlace?> = lastRemoved.asStateFlow()

    val uiState: StateFlow<PlacesUiState> = combine(
        placeRepository.observePlaces(),
        weatherRepository.observeAllForecasts(),
        settingsRepository.settings,
        searchState,
        locationState,
    ) { places, forecasts, settings, search, loc ->
        val forecastByPlace = forecasts.associateBy { it.placeId }
        val previews = places.map { place ->
            val forecast = forecastByPlace[place.id]
            SavedPlacePreview(
                place = place,
                currentTemperatureC = forecast?.current?.temperatureC,
                weatherCode = forecast?.current?.weatherCode,
                isDay = forecast?.current?.isDay ?: true,
                atmosphere = forecast?.let {
                    WeatherAtmosphereClassifier.classify(it, clock.millis() / MILLIS_PER_SECOND)
                },
            )
        }
        PlacesUiState(
            isLoaded = true,
            query = search.query,
            isSearching = search.isSearching,
            searchError = search.searchError,
            searchResults = search.results,
            savedPlaces = previews,
            isLocating = loc.isLocating,
            locationError = loc.error,
            settings = settings,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PlacesUiState(),
    )

    fun onQueryChanged(newQuery: String) {
        searchJob?.cancel()
        val trimmed = newQuery.trim()
        if (trimmed.length < 2) {
            searchState.value = SearchState(query = newQuery)
            return
        }
        searchState.value = searchState.value.copy(
            query = newQuery,
            isSearching = true,
            searchError = false,
        )
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            val lang = settingsRepository.settings.first().language.tag
            val result = weatherRepository.searchCities(query = trimmed, language = lang)
            searchState.value = result.fold(
                onSuccess = { list ->
                    SearchState(
                        query = newQuery,
                        isSearching = false,
                        searchError = false,
                        results = list,
                    )
                },
                onFailure = {
                    SearchState(
                        query = newQuery,
                        isSearching = false,
                        searchError = true,
                        results = emptyList(),
                    )
                },
            )
        }
    }

    fun selectSearchResult(
        result: GeocodingPlace,
        onAdded: (placeId: Long) -> Unit,
    ) {
        viewModelScope.launch {
            val id = placeRepository.addFavorite(
                name = result.name,
                latitude = result.latitude,
                longitude = result.longitude,
                countryCode = result.countryCode,
            )
            val saved = placeRepository.getById(id)
            val model = settingsRepository.settings.first().weatherModel
            if (saved != null) {
                launch {
                    weatherRepository.refreshIfStale(place = saved, model = model, force = true)
                }
            }
            searchState.value = SearchState()
            onAdded(id)
        }
    }

    fun resolveAndAddCurrentLocation(
        fallbackName: String,
        onResolved: (placeId: Long) -> Unit,
    ) {
        if (locationState.value.isLocating) return
        lastRemoved.value = null
        viewModelScope.launch {
            locationState.value = LocationState(isLocating = true, error = null)
            when (val result = locationResolver.resolve()) {
                is LocationLookupResult.Resolved -> {
                    val id = placeRepository.upsertCurrentLocation(
                        name = result.resolvedName ?: fallbackName,
                        latitude = result.latitude,
                        longitude = result.longitude,
                        countryCode = result.countryCode,
                        countyCode = result.countyCode,
                    )
                    val saved = placeRepository.getById(id)
                    val model = settingsRepository.settings.first().weatherModel
                    if (saved != null) {
                        launch {
                            weatherRepository.refreshIfStale(place = saved, model = model, force = true)
                        }
                    }
                    locationState.value = LocationState(isLocating = false, error = null)
                    onResolved(id)
                }

                LocationLookupResult.PermissionDenied -> {
                    locationState.value = LocationState(
                        isLocating = false,
                        error = LocationErrorKind.PERMISSION_DENIED,
                    )
                }

                LocationLookupResult.LocationDisabled -> {
                    locationState.value = LocationState(
                        isLocating = false,
                        error = LocationErrorKind.LOCATION_DISABLED,
                    )
                }

                LocationLookupResult.Unavailable -> {
                    locationState.value = LocationState(
                        isLocating = false,
                        error = LocationErrorKind.UNAVAILABLE,
                    )
                }
            }
        }
    }

    fun reportPermissionDenied() {
        locationState.value = LocationState(
            isLocating = false,
            error = LocationErrorKind.PERMISSION_DENIED,
        )
    }

    fun movePlaceUp(index: Int) {
        val current = uiState.value.savedPlaces.map { it.place.id }
        if (index <= 0 || index >= current.size) return
        val mutable = current.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(index - 1, item)
        viewModelScope.launch {
            placeRepository.reorderPlaces(mutable)
        }
    }

    fun movePlaceDown(index: Int) {
        val current = uiState.value.savedPlaces.map { it.place.id }
        if (index < 0 || index >= current.lastIndex) return
        val mutable = current.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(index + 1, item)
        viewModelScope.launch {
            placeRepository.reorderPlaces(mutable)
        }
    }

    fun deletePlace(placeId: Long) {
        viewModelScope.launch {
            val place = placeRepository.getById(placeId) ?: return@launch
            placeRepository.deleteById(placeId)
            lastRemoved.value = place
        }
    }

    /** Same id and position as before, so widgets and notifications find it again. */
    fun undoDelete() {
        val place = lastRemoved.value ?: return
        lastRemoved.value = null
        viewModelScope.launch {
            placeRepository.upsert(place)
            val model = settingsRepository.settings.first().weatherModel
            weatherRepository.refreshIfStale(place = place, model = model, force = false)
        }
    }

    fun forgetRemovedPlace() {
        lastRemoved.value = null
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1_000L
        const val SEARCH_DEBOUNCE_MS = 350L
    }
}
