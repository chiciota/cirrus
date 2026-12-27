package io.github.chiciota.cirrus.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chiciota.cirrus.data.local.SettingsRepository
import io.github.chiciota.cirrus.data.location.CurrentLocationResolver
import io.github.chiciota.cirrus.data.location.LocationLookupResult
import io.github.chiciota.cirrus.data.repository.PlaceRepository
import io.github.chiciota.cirrus.data.repository.WeatherRefreshResult
import io.github.chiciota.cirrus.data.repository.WeatherRepository
import io.github.chiciota.cirrus.domain.model.WeatherModel
import io.github.chiciota.cirrus.ui.places.LocationErrorKind
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val placeRepository: PlaceRepository,
    private val weatherRepository: WeatherRepository,
    private val settingsRepository: SettingsRepository,
    private val locationResolver: CurrentLocationResolver,
    private val clock: Clock,
) : ViewModel() {

    private data class StatusOverlay(
        val refreshingPlaceIds: Set<Long> = emptySet(),
        val failedPlaceIds: Set<Long> = emptySet(),
        val selectedPlaceId: Long? = null,
        val isLocating: Boolean = false,
        val locationNotice: LocationErrorKind? = null,
    )

    private val overlay = MutableStateFlow(StatusOverlay())

    val screenState: StateFlow<HomeScreenState> = combine(
        placeRepository.observePlaces(),
        weatherRepository.observeAllForecasts(),
        settingsRepository.settings,
        overlay,
    ) { places, forecasts, settings, status ->
        val forecastByPlace = forecasts.associateBy { it.placeId }
        val pages = places.map { place ->
            val forecast = forecastByPlace[place.id]
            val isRefreshing = place.id in status.refreshingPlaceIds
            val lastFailed = place.id in status.failedPlaceIds

            when {
                forecast != null -> PlaceWeatherPage.Ready(
                    place = place,
                    content = HomeUiMapper.mapToContent(
                        place = place,
                        forecast = forecast,
                        nowEpochMillis = clock.millis(),
                        displayZoneId = ZoneId.systemDefault(),
                        isOffline = lastFailed,
                        isRefreshing = isRefreshing,
                    ),
                )

                lastFailed && !isRefreshing -> PlaceWeatherPage.Error(place = place)
                else -> PlaceWeatherPage.Loading(place = place)
            }
        }

        HomeScreenState(
            pages = pages,
            selectedPlaceId = status.selectedPlaceId,
            settings = settings,
            isLocating = status.isLocating,
            locationNotice = status.locationNotice,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeScreenState(),
    )

    init {
        viewModelScope.launch {
            settingsRepository.ensureDefaultLanguagePersisted()
        }
        viewModelScope.launch {
            settingsRepository.settings
                .map { it.weatherModel }
                .distinctUntilChanged()
                .collect { model ->
                    refreshAllPlaces(model = model, force = false)
                }
        }
        refreshCurrentLocationInBackgroundIfSaved()
    }

    fun refreshAllPlaces(
        model: WeatherModel? = null,
        force: Boolean = false,
    ) {
        viewModelScope.launch {
            val activeModel = model ?: settingsRepository.settings.first().weatherModel
            val places = placeRepository.getPlaces()
            if (places.isEmpty()) return@launch

            val ids = places.map { it.id }.toSet()
            overlay.value = overlay.value.copy(
                refreshingPlaceIds = overlay.value.refreshingPlaceIds + ids,
            )

            val failed = mutableSetOf<Long>()
            val succeeded = mutableSetOf<Long>()
            for (place in places) {
                when (weatherRepository.refreshIfStale(place = place, model = activeModel, force = force)) {
                    is WeatherRefreshResult.Error -> failed += place.id
                    WeatherRefreshResult.UpToDate,
                    is WeatherRefreshResult.Updated,
                    -> succeeded += place.id
                }
            }

            overlay.value = overlay.value.copy(
                refreshingPlaceIds = overlay.value.refreshingPlaceIds - ids,
                failedPlaceIds = (overlay.value.failedPlaceIds - succeeded) + failed,
            )
        }
    }

    fun refreshPlace(placeId: Long, force: Boolean = true) {
        viewModelScope.launch {
            val place = placeRepository.getById(placeId) ?: return@launch
            val activeModel = settingsRepository.settings.first().weatherModel

            overlay.value = overlay.value.copy(
                refreshingPlaceIds = overlay.value.refreshingPlaceIds + placeId,
            )

            val result = weatherRepository.refreshIfStale(
                place = place,
                model = activeModel,
                force = force,
            )

            overlay.value = overlay.value.copy(
                refreshingPlaceIds = overlay.value.refreshingPlaceIds - placeId,
                failedPlaceIds = if (result is WeatherRefreshResult.Error) {
                    overlay.value.failedPlaceIds + placeId
                } else {
                    overlay.value.failedPlaceIds - placeId
                },
            )
        }
    }

    fun selectPlace(placeId: Long) {
        overlay.value = overlay.value.copy(selectedPlaceId = placeId)
    }

    fun consumeSelectedPlace() {
        if (overlay.value.selectedPlaceId != null) {
            overlay.value = overlay.value.copy(selectedPlaceId = null)
        }
    }

    /**
     * Requests the device's coarse location off the main UI rendering path without blocking saved
     * weather data. On failure, keeps the last saved place intact and exposes [HomeScreenState.locationNotice].
     */
    fun requestCurrentLocation(fallbackName: String) {
        if (overlay.value.isLocating) return
        viewModelScope.launch {
            overlay.value = overlay.value.copy(isLocating = true, locationNotice = null)
            when (val result = locationResolver.resolve()) {
                is LocationLookupResult.Resolved -> {
                    val id = placeRepository.upsertCurrentLocation(
                        name = result.resolvedName ?: fallbackName,
                        latitude = result.latitude,
                        longitude = result.longitude,
                        countryCode = result.countryCode,
                        countyCode = result.countyCode,
                    )
                    overlay.value = overlay.value.copy(
                        isLocating = false,
                        locationNotice = null,
                        selectedPlaceId = id,
                    )
                    refreshPlace(placeId = id, force = true)
                }

                LocationLookupResult.PermissionDenied -> {
                    overlay.value = overlay.value.copy(
                        isLocating = false,
                        locationNotice = LocationErrorKind.PERMISSION_DENIED,
                    )
                }

                LocationLookupResult.LocationDisabled -> {
                    overlay.value = overlay.value.copy(
                        isLocating = false,
                        locationNotice = LocationErrorKind.LOCATION_DISABLED,
                    )
                }

                LocationLookupResult.Unavailable -> {
                    overlay.value = overlay.value.copy(
                        isLocating = false,
                        locationNotice = LocationErrorKind.UNAVAILABLE,
                    )
                }
            }
        }
    }

    fun reportLocationPermissionDenied() {
        overlay.value = overlay.value.copy(
            isLocating = false,
            locationNotice = LocationErrorKind.PERMISSION_DENIED,
        )
    }

    fun dismissLocationNotice() {
        overlay.value = overlay.value.copy(locationNotice = null)
    }

    private fun refreshCurrentLocationInBackgroundIfSaved() {
        viewModelScope.launch {
            val existingCurrent = placeRepository.getPlaces().firstOrNull { it.isCurrentLocation }
                ?: return@launch
            when (val result = locationResolver.resolve()) {
                is LocationLookupResult.Resolved -> {
                    val id = placeRepository.upsertCurrentLocation(
                        name = result.resolvedName ?: existingCurrent.name,
                        latitude = result.latitude,
                        longitude = result.longitude,
                        countryCode = result.countryCode,
                        countyCode = result.countyCode,
                    )
                    refreshPlace(placeId = id, force = false)
                }

                LocationLookupResult.PermissionDenied -> {
                    overlay.value = overlay.value.copy(
                        locationNotice = LocationErrorKind.PERMISSION_DENIED,
                    )
                }

                LocationLookupResult.LocationDisabled -> {
                    overlay.value = overlay.value.copy(
                        locationNotice = LocationErrorKind.LOCATION_DISABLED,
                    )
                }

                LocationLookupResult.Unavailable -> {
                    overlay.value = overlay.value.copy(
                        locationNotice = LocationErrorKind.UNAVAILABLE,
                    )
                }
            }
        }
    }
}
