package io.github.chiciota.cirrus.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.chiciota.cirrus.data.local.CirrusDatabase
import io.github.chiciota.cirrus.data.local.dao.AlertFeedDao
import io.github.chiciota.cirrus.data.local.dao.ForecastDao
import io.github.chiciota.cirrus.data.local.dao.PlaceDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideCirrusDatabase(
        @ApplicationContext context: Context,
    ): CirrusDatabase = Room.databaseBuilder(
        context,
        CirrusDatabase::class.java,
        "cirrus.db",
    )
        .addMigrations(CirrusDatabase.MIGRATION_1_2, CirrusDatabase.MIGRATION_2_3)
        .build()

    @Provides
    fun providePlaceDao(database: CirrusDatabase): PlaceDao = database.placeDao()

    @Provides
    fun provideForecastDao(database: CirrusDatabase): ForecastDao = database.forecastDao()

    @Provides
    fun provideAlertFeedDao(database: CirrusDatabase): AlertFeedDao = database.alertFeedDao()
}
