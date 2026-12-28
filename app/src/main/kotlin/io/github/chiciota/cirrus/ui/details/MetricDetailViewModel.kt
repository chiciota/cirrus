package io.github.chiciota.cirrus.ui.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoTimeParser
import io.github.chiciota.cirrus.data.repository.PlaceRepository
import io.github.chiciota.cirrus.data.repository.WeatherRepository
import io.github.chiciota.cirrus.domain.MetricDetailBuilder
import io.github.chiciota.cirrus.domain.model.MetricDetail
import io.github.chiciota.cirrus.domain.model.MetricKind
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

data class MetricDetailUiState(
    val isLoading: Boolean = true,
    val detail: MetricDetail? = null,
)

/** Builds the charts of one metric from the forecast cached in Room. It never calls the network. */
@HiltViewModel
class MetricDetailViewModel @Inject constructor(
    private val placeRepository: PlaceRepository,
    private val weatherRepository: WeatherRepository,
    private val clock: Clock,
) : ViewModel() {

    private data class Target(val placeId: Long, val kind: MetricKind)

    private val target = MutableStateFlow<Target?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<MetricDetailUiState> = target
        .filterNotNull()
        .flatMapLatest { (placeId, kind) ->
            combine(
                placeRepository.observePlaces(),
                weatherRepository.observeForecast(placeId),
            ) { places, forecast ->
                val place = places.firstOrNull { it.id == placeId }
                val detail = if (place != null && forecast != null) {
                    MetricDetailBuilder.build(
                        kind = kind,
                        forecast = forecast,
                        latitude = place.latitude,
                        longitude = place.longitude,
                        nowEpochSeconds = clock.instant().epochSecond,
                        zone = OpenMeteoTimeParser.resolveZoneId(
                            forecast.timezone,
                            forecast.utcOffsetSeconds,
                        ),
                    )
                } else {
                    null
                }
                MetricDetailUiState(isLoading = false, detail = detail)
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = MetricDetailUiState(),
        )

    fun show(placeId: Long, kind: MetricKind) {
        target.value = Target(placeId, kind)
    }
}
