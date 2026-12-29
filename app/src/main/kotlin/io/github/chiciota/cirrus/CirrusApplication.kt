package io.github.chiciota.cirrus

import android.app.Application
import android.content.res.Configuration
import dagger.hilt.android.HiltAndroidApp
import io.github.chiciota.cirrus.background.BackgroundCoordinator
import io.github.chiciota.cirrus.data.local.AppLocaleManager
import javax.inject.Inject

@HiltAndroidApp
class CirrusApplication : Application() {

    @Inject
    lateinit var backgroundCoordinator: BackgroundCoordinator

    override fun onCreate() {
        super.onCreate()
        AppLocaleManager.ensureDefaultEnglishOnFirstLaunch(this)
        backgroundCoordinator.start()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        backgroundCoordinator.onConfigurationChanged()
    }
}
