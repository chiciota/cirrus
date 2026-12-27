package io.github.chiciota.cirrus

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import io.github.chiciota.cirrus.data.local.AppLocaleManager

@HiltAndroidApp
class CirrusApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLocaleManager.ensureDefaultEnglishOnFirstLaunch(this)
    }
}
