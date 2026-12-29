package io.github.chiciota.cirrus.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.chiciota.cirrus.data.remote.radar.RainViewerRadarSource
import io.github.chiciota.cirrus.domain.RadarSource
import io.github.chiciota.cirrus.ui.radar.MapEngine
import io.github.chiciota.cirrus.ui.radar.MapLibreEngine

@Module
@InstallIn(SingletonComponent::class)
abstract class RadarModule {
    @Binds
    abstract fun bindRadarSource(impl: RainViewerRadarSource): RadarSource

    @Binds
    abstract fun bindMapEngine(impl: MapLibreEngine): MapEngine
}
