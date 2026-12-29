package io.github.chiciota.cirrus.data.local

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import io.github.chiciota.cirrus.domain.model.AppLanguage
import java.util.Locale

/**
 * Enforces English as the explicit default language on first launch (even on Romanian-locale
 * devices) and applies user-chosen language changes without requiring a manual app restart.
 *
 * Uses a lightweight synchronous SharedPreferences mirror alongside DataStore so
 * [wrapBaseContext] can configure resources cleanly before the first Activity frame on API 26-32,
 * while syncing platform [LocaleManager] on Android 13+ (API 33+).
 */
object AppLocaleManager {

    private const val PREFS_NAME = "cirrus_locale_sync"
    private const val KEY_LANGUAGE_TAG = "language_tag"

    fun ensureDefaultEnglishOnFirstLaunch(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_LANGUAGE_TAG, null)
        val language = if (saved == null) {
            prefs.edit { putString(KEY_LANGUAGE_TAG, AppLanguage.ENGLISH.tag) }
            AppLanguage.ENGLISH
        } else {
            AppLanguage.fromTag(saved)
        }

        Locale.setDefault(Locale.forLanguageTag(language.tag))
        syncPlatformLocaleManager(context, language)
        return language
    }

    fun getSavedLanguage(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_LANGUAGE_TAG, null)
        return if (saved == null) {
            prefs.edit { putString(KEY_LANGUAGE_TAG, AppLanguage.ENGLISH.tag) }
            AppLanguage.ENGLISH
        } else {
            AppLanguage.fromTag(saved)
        }
    }

    fun applyLanguage(
        context: Context,
        language: AppLanguage,
        activity: Activity? = null,
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val previous = prefs.getString(KEY_LANGUAGE_TAG, null)
        prefs.edit { putString(KEY_LANGUAGE_TAG, language.tag) }
        Locale.setDefault(Locale.forLanguageTag(language.tag))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            syncPlatformLocaleManager(context, language)
        } else if (previous != language.tag) {
            activity?.recreate()
        }
    }

    fun wrapBaseContext(base: Context): Context {
        val language = getSavedLanguage(base)
        Locale.setDefault(Locale.forLanguageTag(language.tag))
        return localizedContext(base, language)
    }

    /** Resources in the app language for text shown outside the app: notifications and widgets. */
    fun localizedContext(base: Context, language: AppLanguage): Context {
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(Locale.forLanguageTag(language.tag)))
        return base.createConfigurationContext(config)
    }

    private fun syncPlatformLocaleManager(context: Context, language: AppLanguage) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val localeManager = context.getSystemService(LocaleManager::class.java) ?: return
        val currentTags = localeManager.applicationLocales.toLanguageTags()
        if (!currentTags.equals(language.tag, ignoreCase = true)) {
            localeManager.applicationLocales = LocaleList.forLanguageTags(language.tag)
        }
    }
}
