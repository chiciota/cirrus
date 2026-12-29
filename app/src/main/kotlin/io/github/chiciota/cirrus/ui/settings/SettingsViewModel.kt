package io.github.chiciota.cirrus.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chiciota.cirrus.background.notifications.NotificationCenter
import io.github.chiciota.cirrus.data.local.SettingsRepository
import io.github.chiciota.cirrus.data.repository.PlaceRepository
import io.github.chiciota.cirrus.domain.model.AppLanguage
import io.github.chiciota.cirrus.domain.model.AppSettings
import io.github.chiciota.cirrus.domain.model.BackgroundSettings
import io.github.chiciota.cirrus.domain.model.PressureUnit
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.domain.model.TemperatureUnit
import io.github.chiciota.cirrus.domain.model.ThemePreference
import io.github.chiciota.cirrus.domain.model.WeatherModel
import io.github.chiciota.cirrus.domain.model.WindSpeedUnit
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val notificationCenter: NotificationCenter,
    placeRepository: PlaceRepository,
) : ViewModel() {

    // Null until read. The screen must not open on default values and then animate to the real ones.
    val settings: StateFlow<AppSettings?> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = null,
    )

    val places: StateFlow<List<SavedPlace>?> = placeRepository.observePlaces().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = null,
    )

    fun setLanguage(language: AppLanguage, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            settingsRepository.setLanguage(language)
            onSaved()
        }
    }

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { settingsRepository.setTheme(theme) }
    }

    fun setTemperatureUnit(unit: TemperatureUnit) {
        viewModelScope.launch { settingsRepository.setTemperatureUnit(unit) }
    }

    fun setWindSpeedUnit(unit: WindSpeedUnit) {
        viewModelScope.launch { settingsRepository.setWindSpeedUnit(unit) }
    }

    fun setPressureUnit(unit: PressureUnit) {
        viewModelScope.launch { settingsRepository.setPressureUnit(unit) }
    }

    fun setWeatherModel(model: WeatherModel) {
        viewModelScope.launch { settingsRepository.setWeatherModel(model) }
    }

    fun setUpdateCheck(isOn: Boolean) {
        viewModelScope.launch { settingsRepository.setUpdateCheck(isOn) }
    }

    fun updateBackground(change: (BackgroundSettings) -> BackgroundSettings) {
        viewModelScope.launch {
            val before = settingsRepository.settings.first().background
            val after = change(before)
            val isMorningChanged = after.isMorningSummaryOn &&
                (!before.isMorningSummaryOn || after.morningMinuteOfDay != before.morningMinuteOfDay)
            // Must come first: saving the settings already schedules the next summary.
            if (isMorningChanged) notificationCenter.onMorningTimeChosen(after.morningMinuteOfDay)
            settingsRepository.updateBackground(change)
        }
    }
}
