package io.github.chiciota.cirrus.widget

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.util.TypedValue
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.model.ThemePreference
import io.github.chiciota.cirrus.domain.model.TimeOfDayBucket
import io.github.chiciota.cirrus.domain.model.WeatherAtmosphere
import io.github.chiciota.cirrus.domain.model.WeatherVisualGroup
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.ui.theme.WeatherGradients
import io.github.chiciota.cirrus.widget.WidgetIconRenderer.Layer

/** The app palette, following either the phone theme or the one fixed in the app settings. */
class WidgetColors private constructor(
    val primary: ColorProvider,
    val secondary: ColorProvider,
    val iconLayers: Map<Layer, ColorProvider>,
    @param:DrawableRes val background: Int,
) {
    companion object {
        fun resolve(theme: ThemePreference, context: Context): WidgetColors {
            // One sky for all hours: under light clouds neither a sun nor a moon looks out of place.
            val light = WeatherGradients.paletteFor(
                WeatherAtmosphere(WeatherVisualGroup.CLOUDY, TimeOfDayBucket.DAY),
                darkTheme = false,
            )
            val dark = WeatherGradients.defaultAtmosphere(darkTheme = true)
            return when {
                theme == ThemePreference.LIGHT -> fixed(light, R.drawable.widget_background_light)
                theme == ThemePreference.DARK -> fixed(dark, R.drawable.widget_background_dark)

                // Only newer launchers can switch the colors of a widget that is already drawn.
                Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> if (isNight(context)) {
                    fixed(dark, R.drawable.widget_background_dark)
                } else {
                    fixed(light, R.drawable.widget_background_light)
                }

                else -> WidgetColors(
                    primary = ColorProvider(day = light.onBackdropPrimary, night = dark.onBackdropPrimary),
                    secondary = ColorProvider(day = light.onBackdropSecondary, night = dark.onBackdropSecondary),
                    iconLayers = Layer.entries.associateWith {
                        ColorProvider(day = light.markOf(it), night = dark.markOf(it))
                    },
                    background = R.drawable.widget_background,
                )
            }
        }

        private fun fixed(palette: AtmospherePalette, @DrawableRes background: Int) = WidgetColors(
            primary = ColorProvider(palette.onBackdropPrimary),
            secondary = ColorProvider(palette.onBackdropSecondary),
            iconLayers = Layer.entries.associateWith { ColorProvider(palette.markOf(it)) },
            background = background,
        )

        private fun AtmospherePalette.markOf(layer: Layer): Color = when (layer) {
            Layer.LIGHT -> weather.sun
            Layer.CLOUD -> weather.cloud
            Layer.FALL -> weather.rain
            // The dark theme has no edges of its own, but the rays and the fog are part of this layer.
            Layer.LIGHT_EDGE -> weather.sunEdge.takeIf { it != Color.Transparent } ?: weather.sun
            Layer.CLOUD_EDGE -> weather.cloudEdge.takeIf { it != Color.Transparent } ?: weather.cloudShade
        }

        private fun isNight(context: Context): Boolean =
            context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                Configuration.UI_MODE_NIGHT_YES
    }
}

/**
 * Text sizes that follow the font size chosen on the phone for as long as the widget has room.
 * A widget cannot scroll, so text that grows further would only be cut off.
 */
class WidgetTextScale(private val context: Context, private val maxScale: Float) {

    fun size(baseSp: Float): TextUnit {
        val metrics = context.resources.displayMetrics
        val wantedPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, baseSp, metrics)
        val allowedPx = baseSp * maxScale.coerceAtLeast(MIN_SCALE) * metrics.density
        val px = minOf(wantedPx, allowedPx)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            TypedValue.deriveDimension(TypedValue.COMPLEX_UNIT_SP, px, metrics).sp
        } else {
            (px / metrics.density / context.resources.configuration.fontScale).sp
        }
    }

    private companion object {
        const val MIN_SCALE = 0.8f
    }
}
