package io.github.chiciota.cirrus.background

import android.content.Context
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.github.chiciota.cirrus.widget.WidgetStateLoader

/** Dependencies for classes that Android creates itself: workers, receivers and widgets. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface BackgroundEntryPoint {
    fun refresher(): BackgroundRefresher
    fun scheduler(): BackgroundScheduler
    fun widgetStateLoader(): WidgetStateLoader

    companion object {
        fun from(context: Context): BackgroundEntryPoint =
            EntryPointAccessors.fromApplication(context.applicationContext, BackgroundEntryPoint::class.java)
    }
}
