package io.github.chiciota.cirrus.ui.components

import io.github.chiciota.cirrus.ui.theme.WeatherInks

/** Levels of the European air quality index. The last one has no upper limit. */
fun airQualityBands(inks: WeatherInks): List<LevelBand> =
    inks.airQuality.mapIndexed { index, color -> LevelBand((index + 1) * AQI_LEVEL_WIDTH, color) }

/** Levels of the World Health Organization, in the colours the air quality scale already uses. */
fun uvBands(inks: WeatherInks): List<LevelBand> =
    listOf(3.0 to 0, 6.0 to 2, 8.0 to 3, 11.0 to 4, 13.0 to 5)
        .map { (until, color) -> LevelBand(until, inks.airQuality[color]) }

private const val AQI_LEVEL_WIDTH = 20.0
