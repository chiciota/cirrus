package io.github.chiciota.cirrus.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.chiciota.cirrus.background.notifications.AndroidNotificationPoster
import io.github.chiciota.cirrus.background.notifications.LocalizedNotificationContentFactory
import io.github.chiciota.cirrus.background.notifications.NotificationContentFactory
import io.github.chiciota.cirrus.background.notifications.NotificationPoster
import io.github.chiciota.cirrus.background.notifications.PhoneZone
import java.time.ZoneId

@Module
@InstallIn(SingletonComponent::class)
abstract class BackgroundModule {
    @Binds
    abstract fun bindNotificationPoster(impl: AndroidNotificationPoster): NotificationPoster

    @Binds
    abstract fun bindNotificationContentFactory(
        impl: LocalizedNotificationContentFactory,
    ): NotificationContentFactory

    companion object {
        @Provides
        fun providePhoneZone(): PhoneZone = PhoneZone { ZoneId.systemDefault() }
    }
}
