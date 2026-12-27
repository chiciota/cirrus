package io.github.chiciota.cirrus.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chiciota.cirrus.data.repository.PlaceRepository
import io.github.chiciota.cirrus.domain.model.SavedPlace
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val savedPlaces: List<SavedPlace> = emptyList(),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    placeRepository: PlaceRepository,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = placeRepository
        .observePlaces()
        .map { places -> HomeUiState(savedPlaces = places) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = HomeUiState(),
        )
}
