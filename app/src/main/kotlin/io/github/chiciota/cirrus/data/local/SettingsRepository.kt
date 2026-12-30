package io.github.chiciota.cirrus.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.chiciota.cirrus.domain.model.AppLanguage
import io.github.chiciota.cirrus.domain.model.AppSettings
import io.github.chiciota.cirrus.domain.model.BackgroundSettings
import io.github.chiciota.cirrus.domain.model.PressureUnit
import io.github.chiciota.cirrus.domain.model.TemperatureUnit
import io.github.chiciota.cirrus.domain.model.ThemePreference
import io.github.chiciota.cirrus.domain.model.WeatherModel
import io.github.chiciota.cirrus.domain.model.WidgetBackground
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
            background = readBackground(prefs),
            isUpdateCheckOn = prefs[KEY_UPDATE_CHECK] ?: true,
        )
    }

    private fun readBackground(prefs: Preferences): BackgroundSettings {
        val defaults = BackgroundSettings()
        return BackgroundSettings(
            fixedPlaceId = prefs[KEY_BACKGROUND_PLACE],
            widgetBackground = enumByNameOrDefault(prefs[KEY_WIDGET_BACKGROUND], defaults.widgetBackground),
            isMorningSummaryOn = prefs[KEY_MORNING_ON] ?: defaults.isMorningSummaryOn,
            morningMinuteOfDay = prefs[KEY_MORNING_MINUTE]?.takeIf { it in 0 until MINUTES_PER_DAY }
                ?: defaults.morningMinuteOfDay,
            areOfficialWarningsOn = prefs[KEY_OFFICIAL_ON] ?: defaults.areOfficialWarningsOn,
            isRainAlertOn = prefs[KEY_RAIN_ON] ?: defaults.isRainAlertOn,
            rainThreshold = enumByNameOrDefault(prefs[KEY_RAIN_LIMIT], defaults.rainThreshold),
            isFrostAlertOn = prefs[KEY_FROST_ON] ?: defaults.isFrostAlertOn,
            frostThreshold = enumByNameOrDefault(prefs[KEY_FROST_LIMIT], defaults.frostThreshold),
            isWindAlertOn = prefs[KEY_WIND_ON] ?: defaults.isWindAlertOn,
            windThreshold = enumByNameOrDefault(prefs[KEY_WIND_LIMIT], defaults.windThreshold),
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

    suspend fun setUpdateCheck(isOn: Boolean) {
        dataStore.edit { it[KEY_UPDATE_CHECK] = isOn }
    }

    suspend fun updateBackground(change: (BackgroundSettings) -> BackgroundSettings) {
        dataStore.edit { prefs ->
            val updated = change(readBackground(prefs))
            val fixedPlaceId = updated.fixedPlaceId
            if (fixedPlaceId == null) {
                prefs.remove(KEY_BACKGROUND_PLACE)
            } else {
                prefs[KEY_BACKGROUND_PLACE] = fixedPlaceId
            }
            prefs[KEY_WIDGET_BACKGROUND] = updated.widgetBackground.name
            prefs[KEY_MORNING_ON] = updated.isMorningSummaryOn
            prefs[KEY_MORNING_MINUTE] = updated.morningMinuteOfDay
            prefs[KEY_OFFICIAL_ON] = updated.areOfficialWarningsOn
            prefs[KEY_RAIN_ON] = updated.isRainAlertOn
            prefs[KEY_RAIN_LIMIT] = updated.rainThreshold.name
            prefs[KEY_FROST_ON] = updated.isFrostAlertOn
            prefs[KEY_FROST_LIMIT] = updated.frostThreshold.name
            prefs[KEY_WIND_ON] = updated.isWindAlertOn
            prefs[KEY_WIND_LIMIT] = updated.windThreshold.name
        }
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
        val KEY_UPDATE_CHECK = booleanPreferencesKey("update_check_on")

        const val MINUTES_PER_DAY = 24 * 60
        val KEY_BACKGROUND_PLACE = longPreferencesKey("background_place_id")
        val KEY_WIDGET_BACKGROUND = stringPreferencesKey("widget_background")
        val KEY_MORNING_ON = booleanPreferencesKey("morning_summary_on")
        val KEY_MORNING_MINUTE = intPreferencesKey("morning_summary_minute")
        val KEY_OFFICIAL_ON = booleanPreferencesKey("official_warnings_on")
        val KEY_RAIN_ON = booleanPreferencesKey("rain_alert_on")
        val KEY_RAIN_LIMIT = stringPreferencesKey("rain_alert_limit")
        val KEY_FROST_ON = booleanPreferencesKey("frost_alert_on")
        val KEY_FROST_LIMIT = stringPreferencesKey("frost_alert_limit")
        val KEY_WIND_ON = booleanPreferencesKey("wind_alert_on")
        val KEY_WIND_LIMIT = stringPreferencesKey("wind_alert_limit")
    }
}
