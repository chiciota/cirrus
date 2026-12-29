package io.github.chiciota.cirrus.ui.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chiciota.cirrus.data.repository.AvailableUpdate
import io.github.chiciota.cirrus.data.repository.UpdateRepository
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val updateRepository: UpdateRepository,
) : ViewModel() {

    val availableUpdate: StateFlow<AvailableUpdate?> = updateRepository.availableUpdate.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = null,
    )

    fun onAppForeground() {
        viewModelScope.launch {
            delay(AFTER_WEATHER_MILLIS)
            updateRepository.checkIfDue()
        }
    }

    fun dismiss() {
        viewModelScope.launch { updateRepository.dismiss() }
    }

    private companion object {
        /** The forecast goes first. */
        const val AFTER_WEATHER_MILLIS = 3_000L
    }
}
