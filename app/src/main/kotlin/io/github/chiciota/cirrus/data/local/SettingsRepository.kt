package io.github.chiciota.cirrus.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.chiciota.cirrus.domain.model.AppLanguage
import io.github.chiciota.cirrus.domain.model.AppSettings
import io.github.chiciota.cirrus.domain.model.PressureUnit
import io.github.chiciota.cirrus.domain.model.TemperatureUnit
import io.github.chiciota.cirrus.domain.model.ThemePreference
import io.github.chiciota.cirrus.domain.model.WeatherModel
import io.github.chiciota.cirrus.domain.model.WindSpeedUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            language = AppLanguage.fromTag(prefs[KEY_LANGUAGE]),
            theme = enumByNameOrDefault(prefs[KEY_THEME], ThemePreference.SYSTEM),
            temperatureUnit = enumByNameOrDefault(prefs[KEY_TEMP_UNIT], TemperatureUnit.CELSIUS),
            windSpeedUnit = enumByNameOrDefault(prefs[KEY_WIND_UNIT], WindSpeedUnit.KMH),
            pressureUnit = enumByNameOrDefault(prefs[KEY_PRESSURE_UNIT], PressureUnit.HPA),
            weatherModel = enumByNameOrDefault(prefs[KEY_WEATHER_MODEL], WeatherModel.AUTO),
        )
    }

    suspend fun ensureDefaultLanguagePersisted() {
        dataStore.edit { prefs ->
            if (prefs[KEY_LANGUAGE] == null) {
                prefs[KEY_LANGUAGE] = AppLanguage.ENGLISH.tag
            }
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { it[KEY_LANGUAGE] = language.tag }
    }

    suspend fun setTheme(theme: ThemePreference) {
        dataStore.edit { it[KEY_THEME] = theme.name }
    }

    suspend fun setTemperatureUnit(unit: TemperatureUnit) {
        dataStore.edit { it[KEY_TEMP_UNIT] = unit.name }
    }

    suspend fun setWindSpeedUnit(unit: WindSpeedUnit) {
        dataStore.edit { it[KEY_WIND_UNIT] = unit.name }
    }

    suspend fun setPressureUnit(unit: PressureUnit) {
        dataStore.edit { it[KEY_PRESSURE_UNIT] = unit.name }
    }

    suspend fun setWeatherModel(model: WeatherModel) {
        dataStore.edit { it[KEY_WEATHER_MODEL] = model.name }
    }

    private inline fun <reified T : Enum<T>> enumByNameOrDefault(raw: String?, default: T): T =
        raw?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default

    private companion object {
        val KEY_LANGUAGE = stringPreferencesKey("language")
        val KEY_THEME = stringPreferencesKey("theme")
        val KEY_TEMP_UNIT = stringPreferencesKey("temperature_unit")
        val KEY_WIND_UNIT = stringPreferencesKey("wind_speed_unit")
        val KEY_PRESSURE_UNIT = stringPreferencesKey("pressure_unit")
        val KEY_WEATHER_MODEL = stringPreferencesKey("weather_model")
    }
}
