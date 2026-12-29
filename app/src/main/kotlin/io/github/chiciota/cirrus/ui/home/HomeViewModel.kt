package io.github.chiciota.cirrus.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chiciota.cirrus.data.local.SettingsRepository
import io.github.chiciota.cirrus.data.location.CurrentLocationResolver
import io.github.chiciota.cirrus.data.location.LocationLookupResult
import io.github.chiciota.cirrus.data.repository.AlertRepository
import io.github.chiciota.cirrus.data.repository.PlaceRepository
import io.github.chiciota.cirrus.data.repository.WeatherRefreshResult
import io.github.chiciota.cirrus.data.repository.WeatherRepository
import io.github.chiciota.cirrus.di.DefaultDispatcher
import io.github.chiciota.cirrus.domain.CountyLocator
import io.github.chiciota.cirrus.domain.model.WeatherModel
import io.github.chiciota.cirrus.ui.places.LocationErrorKind
import java.time.Clock
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val placeRepository: PlaceRepository,
    private val weatherRepository: WeatherRepository,
    private val alertRepository: AlertRepository,
    private val countyLocator: CountyLocator,
    private val settingsRepository: SettingsRepository,
    private val locationResolver: CurrentLocationResolver,
    private val clock: Clock,
    @param:DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private data class StatusOverlay(
        val refreshingPlaceIds: Set<Long> = emptySet(),
        val failedPlaceIds: Set<Long> = emptySet(),
        val selectedPlaceId: Long? = null,
        val isLocating: Boolean = false,
        val locationNotice: LocationErrorKind? = null,
    )

    private val overlay = MutableStateFlow(StatusOverlay())
    /** Kept, so an update of the weather hands the screen the very same lines. */
    private val nearbyBorders = ConcurrentHashMap<Pair<Double, Double>, List<FloatArray>>()
    private var locationJob: Job? = null
    private var locationCheckedAtMillis = 0L

    val screenState: StateFlow<HomeScreenState> = combine(
        placeRepository.observePlaces(),
        weatherRepository.observeAllForecasts(),
        settingsRepository.settings,
        overlay,
        alertRepository.observeFeed(),
    ) { places, forecasts, settings, status, alertFeed ->
        val nowEpochMillis = clock.millis()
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
                        storedForecast = forecast,
                        nowEpochMillis = nowEpochMillis,
                        displayZoneId = ZoneId.systemDefault(),
                        isOffline = lastFailed,
                        alerts = HomeUiMapper.mapAlerts(
                            place = place,
                            feed = alertFeed,
                            countyNames = countyLocator.countyNames,
                            nowEpochMillis = nowEpochMillis,
                        ),
                        nearbyBorders = nearbyBorders.getOrPut(place.latitude to place.longitude) {
                            countyLocator.bordersAround(place.latitude, place.longitude, MAP_REACH_KM)
                        },
                    ),
                    isRefreshing = isRefreshing,
                )

                lastFailed && !isRefreshing -> PlaceWeatherPage.Error(place = place)
                else -> PlaceWeatherPage.Loading(place = place)
            }
        }

        HomeScreenState(
            isLoaded = true,
            pages = pages,
            selectedPlaceId = status.selectedPlaceId,
            settings = settings,
            isLocating = status.isLocating,
            locationNotice = status.locationNotice,
        )
    }.flowOn(defaultDispatcher).stateIn(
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
        viewModelScope.launch {
            // Only for the first Romanian city added later: the start itself is covered above.
            placeRepository.observePlaces()
                .map { places -> places.any { it.countyCode != null } }
                .distinctUntilChanged()
                .drop(1)
                .collect { hasRomanianPlace -> if (hasRomanianPlace) alertRepository.refreshIfStale() }
        }
        refreshSavedLocation()
    }

    private var wasStarted = false

    /**
     * The process often outlives the screen, so returning to the app the next morning must also
     * check for new data. The first start is already covered by [init].
     */
    fun onAppForeground() {
        if (wasStarted) {
            refreshAllPlaces(force = false)
            if (clock.millis() - locationCheckedAtMillis > LOCATION_RECHECK_MILLIS) refreshSavedLocation()
        }
        wasStarted = true
    }

    /** Opened from a widget or a notification. */
    fun openPlace(placeId: Long, updatesLocation: Boolean) {
        selectPlace(placeId)
        if (updatesLocation) refreshSavedLocation()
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

            val alertsJob = launch {
                if (places.any { it.countyCode != null }) alertRepository.refreshIfStale(force)
            }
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

            alertsJob.join()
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

            val alertsJob = launch {
                if (place.countyCode != null) alertRepository.refreshIfStale(force)
            }
            val result = weatherRepository.refreshIfStale(
                place = place,
                model = activeModel,
                force = force,
            )

            alertsJob.join()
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

    /** The widget and the notifications rely on the last location seen while the app was open. */
    private fun refreshSavedLocation() {
        if (locationJob?.isActive == true) return
        locationCheckedAtMillis = clock.millis()
        locationJob = viewModelScope.launch {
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

    private companion object {
        const val MAP_REACH_KM = 220.0
        const val LOCATION_RECHECK_MILLIS = 30L * 60L * 1_000L
    }
}
