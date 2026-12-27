package io.github.chiciota.cirrus.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chiciota.cirrus.data.local.SettingsRepository
import io.github.chiciota.cirrus.domain.model.AppLanguage
import io.github.chiciota.cirrus.domain.model.AppSettings
import io.github.chiciota.cirrus.domain.model.PressureUnit
import io.github.chiciota.cirrus.domain.model.TemperatureUnit
import io.github.chiciota.cirrus.domain.model.ThemePreference
import io.github.chiciota.cirrus.domain.model.WeatherModel
import io.github.chiciota.cirrus.domain.model.WindSpeedUnit
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppSettings(),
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
}
