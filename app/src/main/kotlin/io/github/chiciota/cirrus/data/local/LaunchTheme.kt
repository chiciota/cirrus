package io.github.chiciota.cirrus.data.local

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import io.github.chiciota.cirrus.domain.model.ThemePreference

/**
 * Tells Android which theme the user picked in the app. The start screen is drawn before any app
 * code runs, so without this a dark app would open with a flash of the light phone theme.
 */
object LaunchTheme {

    fun apply(context: Context, theme: ThemePreference) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val mode = when (theme) {
            ThemePreference.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
            ThemePreference.LIGHT -> UiModeManager.MODE_NIGHT_NO
            ThemePreference.DARK -> UiModeManager.MODE_NIGHT_YES
        }
        context.getSystemService(UiModeManager::class.java)?.setApplicationNightMode(mode)
    }
}
