package io.github.chiciota.cirrus.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import io.github.chiciota.cirrus.domain.model.AppLanguage
import io.github.chiciota.cirrus.domain.model.BackgroundSettings
import io.github.chiciota.cirrus.domain.model.FrostThreshold
import io.github.chiciota.cirrus.domain.model.PressureUnit
import io.github.chiciota.cirrus.domain.model.RainThreshold
import io.github.chiciota.cirrus.domain.model.TemperatureUnit
import io.github.chiciota.cirrus.domain.model.ThemePreference
import io.github.chiciota.cirrus.domain.model.WeatherModel
import io.github.chiciota.cirrus.domain.model.WidgetBackground
import io.github.chiciota.cirrus.domain.model.WindSpeedUnit
import io.github.chiciota.cirrus.domain.model.WindThreshold
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SettingsRepositoryTest {

    @Test
    fun defaultsToEnglishAndPersistsAllSettingsCleanly() = runTest {
        val dataStore = InMemoryPreferencesDataStore()
        val repository = SettingsRepository(dataStore)

        repository.ensureDefaultLanguagePersisted()
        val initial = repository.settings.first()
        assertEquals(AppLanguage.ENGLISH, initial.language)
        assertEquals(ThemePreference.SYSTEM, initial.theme)
        assertEquals(TemperatureUnit.CELSIUS, initial.temperatureUnit)
        assertEquals(WindSpeedUnit.KMH, initial.windSpeedUnit)
        assertEquals(PressureUnit.HPA, initial.pressureUnit)
        assertEquals(WeatherModel.AUTO, initial.weatherModel)

        repository.setLanguage(AppLanguage.ROMANIAN)
        repository.setTheme(ThemePreference.DARK)
        repository.setTemperatureUnit(TemperatureUnit.FAHRENHEIT)
        repository.setWindSpeedUnit(WindSpeedUnit.MS)
        repository.setPressureUnit(PressureUnit.MMHG)
        repository.setWeatherModel(WeatherModel.ECMWF)

        val updated = repository.settings.first()
        assertEquals(AppLanguage.ROMANIAN, updated.language)
        assertEquals(ThemePreference.DARK, updated.theme)
        assertEquals(TemperatureUnit.FAHRENHEIT, updated.temperatureUnit)
        assertEquals(WindSpeedUnit.MS, updated.windSpeedUnit)
        assertEquals(PressureUnit.MMHG, updated.pressureUnit)
        assertEquals(WeatherModel.ECMWF, updated.weatherModel)

        // Calling ensureDefaultLanguagePersisted again must NOT overwrite user's chosen Romanian!
        repository.ensureDefaultLanguagePersisted()
        assertEquals(AppLanguage.ROMANIAN, repository.settings.first().language)
    }

    @Test
    fun everyNotificationIsOffAtFirstAndAllBackgroundChoicesArePersisted() = runTest {
        val repository = SettingsRepository(InMemoryPreferencesDataStore())
        assertEquals(BackgroundSettings(), repository.settings.first().background)
        assertFalse(repository.settings.first().background.hasAnyNotification)

        val chosen = BackgroundSettings(
            fixedPlaceId = 7L,
            widgetBackground = WidgetBackground.TRANSPARENT,
            isMorningSummaryOn = true,
            morningMinuteOfDay = 6 * 60 + 45,
            areOfficialWarningsOn = true,
            isRainAlertOn = true,
            rainThreshold = RainThreshold.HEAVY,
            isFrostAlertOn = true,
            frostThreshold = FrostThreshold.SEVERE,
            isWindAlertOn = true,
            windThreshold = WindThreshold.VIOLENT,
        )
        repository.updateBackground { chosen }
        assertEquals(chosen, repository.settings.first().background)

        repository.updateBackground { it.copy(fixedPlaceId = null) }
        assertEquals(chosen.copy(fixedPlaceId = null), repository.settings.first().background)
    }

    internal class InMemoryPreferencesDataStore : DataStore<Preferences> {
        private val mutex = Mutex()
        private val state = MutableStateFlow<Preferences>(emptyPreferences())

        override val data: Flow<Preferences> = state

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
        ): Preferences = mutex.withLock {
            val updated = transform(state.value)
            state.value = updated
            updated
        }
    }
}
