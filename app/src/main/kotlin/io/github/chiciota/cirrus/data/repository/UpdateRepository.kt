package io.github.chiciota.cirrus.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.chiciota.cirrus.data.local.SettingsRepository
import io.github.chiciota.cirrus.data.remote.github.GitHubApi
import io.github.chiciota.cirrus.di.InstalledVersion
import io.github.chiciota.cirrus.domain.AppVersion
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first

/** A newer version on GitHub. [isDismissed] after the user chose to be left alone about it. */
data class AvailableUpdate(val version: String, val isDismissed: Boolean)

/** Looks for a newer version at most once a day, and only while the user allows it. */
@Singleton
class UpdateRepository @Inject constructor(
    private val api: GitHubApi,
    private val dataStore: DataStore<Preferences>,
    private val settingsRepository: SettingsRepository,
    private val clock: Clock,
    @param:InstalledVersion private val installedVersion: String,
) {
    val availableUpdate: Flow<AvailableUpdate?> = combine(
        dataStore.data,
        settingsRepository.settings,
    ) { prefs, settings ->
        prefs[KEY_LATEST]
            ?.takeIf { settings.isUpdateCheckOn && AppVersion.isNewer(it, installedVersion) }
            ?.let { AvailableUpdate(version = it.removePrefix("v"), isDismissed = it == prefs[KEY_DISMISSED]) }
    }.distinctUntilChanged()

    suspend fun checkIfDue() {
        if (!settingsRepository.settings.first().isUpdateCheckOn) return
        val now = clock.millis()
        val lastCheck = dataStore.data.first()[KEY_CHECKED_AT]
        if (lastCheck != null && now - lastCheck in 0 until DAY_MILLIS) return

        // Counted before the request, so a failing service is not asked again the same day either.
        dataStore.edit { it[KEY_CHECKED_AT] = now }
        val tag = try {
            api.getLatestRelease().tagName
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return
        }
        if (AppVersion.parse(tag) != null) dataStore.edit { it[KEY_LATEST] = tag }
    }

    /** Hides the note until an even newer version appears. */
    suspend fun dismiss() {
        dataStore.edit { prefs -> prefs[KEY_LATEST]?.let { prefs[KEY_DISMISSED] = it } }
    }

    companion object {
        /** Always this fixed page, whatever the reply contained. */
        const val RELEASE_PAGE = "https://github.com/chiciota/cirrus/releases/latest"

        private const val DAY_MILLIS = 24L * 60L * 60L * 1_000L
        private val KEY_CHECKED_AT = longPreferencesKey("update_checked_at")
        private val KEY_LATEST = stringPreferencesKey("update_latest_version")
        private val KEY_DISMISSED = stringPreferencesKey("update_dismissed_version")
    }
}
