package io.github.chiciota.cirrus.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.chiciota.cirrus.data.location.AndroidLocationBackend
import io.github.chiciota.cirrus.data.location.AndroidReverseGeocoderBackend
import io.github.chiciota.cirrus.data.location.LocationBackend
import io.github.chiciota.cirrus.data.location.ReverseGeocoderBackend
import io.github.chiciota.cirrus.domain.CountyLocator
import javax.inject.Qualifier
import javax.inject.Singleton

private val Context.cirrusSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cirrus_settings",
)

private val Context.cirrusNotificationLogDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cirrus_notification_log",
)

/** The store that remembers which events were already announced. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class NotificationLog

@Module
@InstallIn(SingletonComponent::class)
abstract class LocationBindingsModule {
    @Binds
    abstract fun bindLocationBackend(impl: AndroidLocationBackend): LocationBackend

    @Binds
    abstract fun bindReverseGeocoderBackend(impl: AndroidReverseGeocoderBackend): ReverseGeocoderBackend
}

@Module
@InstallIn(SingletonComponent::class)
object SettingsAndDomainModule {

    @Provides
    @Singleton
    fun provideSettingsDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = context.cirrusSettingsDataStore

    @Provides
    @Singleton
    @NotificationLog
    fun provideNotificationLogDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = context.cirrusNotificationLogDataStore

    @Provides
    @Singleton
    fun provideCountyLocator(): CountyLocator = CountyLocator.default()
}
