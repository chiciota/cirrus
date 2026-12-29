package io.github.chiciota.cirrus.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import io.github.chiciota.cirrus.domain.model.WeatherAtmosphere

val LocalAtmospherePalette = staticCompositionLocalOf {
    WeatherGradients.defaultAtmosphere(darkTheme = false)
}

val LocalIsDarkTheme = staticCompositionLocalOf { false }

@Composable
fun CirrusTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    atmosphere: WeatherAtmosphere? = null,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) CirrusDarkColorScheme else CirrusLightColorScheme
    val atmospherePalette = if (atmosphere != null) {
        WeatherGradients.paletteFor(atmosphere = atmosphere, darkTheme = darkTheme)
    } else {
        WeatherGradients.defaultAtmosphere(darkTheme = darkTheme)
    }

    CompositionLocalProvider(
        LocalAtmospherePalette provides atmospherePalette,
        LocalIsDarkTheme provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CirrusTypography,
            content = content,
        )
    }
}
