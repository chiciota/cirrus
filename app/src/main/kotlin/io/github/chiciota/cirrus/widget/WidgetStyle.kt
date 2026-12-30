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
import io.github.chiciota.cirrus.domain.model.WidgetBackground
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.ui.theme.WeatherGradients
import io.github.chiciota.cirrus.widget.WidgetIconRenderer.Layer

/** The app palette, following either the phone theme or the one fixed in the app settings. */
class WidgetColors private constructor(
    val primary: ColorProvider,
    val secondary: ColorProvider,
    val iconLayers: Map<Layer, ColorProvider>,
    @param:DrawableRes val background: Int,
    val isTransparent: Boolean,
) {
    companion object {
        fun resolve(
            theme: ThemePreference,
            widgetBackground: WidgetBackground,
            context: Context,
        ): WidgetColors {
            // One sky for all hours: under light clouds neither a sun nor a moon looks out of place.
            val light = WeatherGradients.paletteFor(
                WeatherAtmosphere(WeatherVisualGroup.CLOUDY, TimeOfDayBucket.DAY),
                darkTheme = false,
            )
            val dark = WeatherGradients.defaultAtmosphere(darkTheme = true)

            if (widgetBackground == WidgetBackground.TRANSPARENT) {
                return resolveTransparent(theme, light, dark)
            }

            val lightBg = if (widgetBackground == WidgetBackground.TRANSLUCENT) {
                R.drawable.widget_background_translucent_light
            } else {
                R.drawable.widget_background_light
            }
            val darkBg = if (widgetBackground == WidgetBackground.TRANSLUCENT) {
                R.drawable.widget_background_translucent_dark
            } else {
                R.drawable.widget_background_dark
            }
            val systemBg = if (widgetBackground == WidgetBackground.TRANSLUCENT) {
                R.drawable.widget_background_translucent
            } else {
                R.drawable.widget_background
            }

            return when {
                theme == ThemePreference.LIGHT -> fixed(light, lightBg, isTransparent = false)
                theme == ThemePreference.DARK -> fixed(dark, darkBg, isTransparent = false)

                // Only newer launchers can switch the colors of a widget that is already drawn.
                Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> if (isNight(context)) {
                    fixed(dark, darkBg, isTransparent = false)
                } else {
                    fixed(light, lightBg, isTransparent = false)
                }

                else -> WidgetColors(
                    primary = ColorProvider(day = light.onBackdropPrimary, night = dark.onBackdropPrimary),
                    secondary = ColorProvider(day = light.onBackdropSecondary, night = dark.onBackdropSecondary),
                    iconLayers = Layer.entries.associateWith {
                        ColorProvider(day = light.markOf(it), night = dark.markOf(it))
                    },
                    background = systemBg,
                    isTransparent = false,
                )
            }
        }

        /**
         * Over photo wallpapers, white text with a soft dark veil stays readable across both light
         * and dark photos unless the user explicitly chose the light theme.
         */
        private fun resolveTransparent(
            theme: ThemePreference,
            light: AtmospherePalette,
            dark: AtmospherePalette,
        ): WidgetColors = if (theme == ThemePreference.LIGHT) {
            WidgetColors(
                primary = ColorProvider(light.onBackdropPrimary),
                secondary = ColorProvider(Color(0xFF23323D)),
                iconLayers = Layer.entries.associateWith { ColorProvider(light.markOf(it)) },
                background = R.drawable.widget_background_transparent_light,
                isTransparent = true,
            )
        } else {
            WidgetColors(
                primary = ColorProvider(Color.White),
                secondary = ColorProvider(Color(0xFFE8EEF2)),
                iconLayers = Layer.entries.associateWith { ColorProvider(dark.markOf(it)) },
                background = R.drawable.widget_background_transparent_dark,
                isTransparent = true,
            )
        }

        private fun fixed(
            palette: AtmospherePalette,
            @DrawableRes background: Int,
            isTransparent: Boolean,
        ) = WidgetColors(
            primary = ColorProvider(palette.onBackdropPrimary),
            secondary = ColorProvider(palette.onBackdropSecondary),
            iconLayers = Layer.entries.associateWith { ColorProvider(palette.markOf(it)) },
            background = background,
            isTransparent = isTransparent,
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
