package io.github.chiciota.cirrus.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import io.github.chiciota.cirrus.domain.model.TimeOfDayBucket
import io.github.chiciota.cirrus.domain.model.WeatherAtmosphere
import io.github.chiciota.cirrus.domain.model.WeatherVisualGroup

@Immutable
data class AtmospherePalette(
    val top: Color,
    val middle: Color,
    val bottom: Color,
    val onBackdropPrimary: Color,
    val onBackdropSecondary: Color,
    /** Controls and links. It is ink, not a hue: in this app a colour always means weather. */
    val accent: Color,
    val onAccent: Color,
    /** A veil of light over the sky. A card has no outline; it is only a little brighter. */
    val cardSurface: Color,
    /** Lines between rows and empty tracks. */
    val hairline: Color,
    val onCardPrimary: Color,
    val onCardSecondary: Color,
    /** Chart marks only. The pair stays distinguishable with colour-vision deficiencies. */
    val chartPrimary: Color,
    val chartSecondary: Color,
    val weather: WeatherInks,
)

/** What the weather itself is drawn with. An edge is transparent where the fill stands out alone. */
@Immutable
data class WeatherInks(
    val sun: Color,
    val sunEdge: Color,
    val moon: Color,
    val moonEdge: Color,
    val cloud: Color,
    val cloudShade: Color,
    val cloudEdge: Color,
    val cloudBehind: Color,
    val rain: Color,
    val ice: Color,
    val snow: Color,
    val bolt: Color,
    /** From freezing to hot, one colour for each of [ThermalScale.CELSIUS]. */
    val thermal: List<Color>,
    /** European air quality index, from good to extremely poor. */
    val airQuality: List<Color>,
    /** The lit part is the brighter one in both themes; otherwise the phase would look inverted. */
    val moonLit: Color,
    val moonShadow: Color,
)

@Immutable
data class AlertBannerColors(
    val container: Color,
    val border: Color,
    val content: Color,
    val badge: Color,
    val onBadge: Color,
)

/**
 * 5 weather groups x 4 times of day x 2 themes (light & dark) = 40 calm atmospheric gradients.
 * Each group has its own hue: blue when clear, slate under clouds, grey in fog, petrol in rain,
 * violet in a storm. Dawn and dusk warm up towards the horizon, at the bottom.
 * Every text color is calibrated for WCAG AA (>= 4.5:1) contrast against every stop.
 */
object WeatherGradients {

    private val LightPrimaryInk = Color(0xFF14202B)
    private val LightSecondaryInk = Color(0xFF35454F)

    private val LightWeather = WeatherInks(
        sun = Color(0xFFF7B02E),
        sunEdge = Color(0xFF925700),
        moon = Color(0xFFF1CF74),
        moonEdge = Color(0xFF7F6014),
        cloud = Color(0xFFFFFFFF),
        cloudShade = Color(0xFFCBD8E1),
        cloudEdge = Color(0xFF536775),
        cloudBehind = Color(0xFFA9BAC6),
        rain = Color(0xFF1A5E9E),
        ice = Color(0xFF0E6E80),
        snow = Color(0xFF446982),
        bolt = Color(0xFF995300),
        thermal = listOf(
            Color(0xFF5B55B8),
            Color(0xFF2B60B4),
            Color(0xFF176B90),
            Color(0xFF23705A),
            Color(0xFF7D6000),
            Color(0xFFA04C08),
            Color(0xFFAD2F26),
        ),
        airQuality = listOf(
            Color(0xFF23705A),
            Color(0xFF576C11),
            Color(0xFF845E00),
            Color(0xFFA8471A),
            Color(0xFFA32642),
            Color(0xFF713A8C),
        ),
        moonLit = Color(0xFFF7EFD8),
        moonShadow = Color(0xFF465766),
    )

    private val DarkPrimaryInk = Color(0xFFF3F6F8)
    private val DarkSecondaryInk = Color(0xFFC9D3DB)

    private val DarkWeather = WeatherInks(
        sun = Color(0xFFF8C05A),
        sunEdge = Color.Transparent,
        moon = Color(0xFFF2DDA4),
        moonEdge = Color.Transparent,
        cloud = Color(0xFFF4F7F9),
        cloudShade = Color(0xFFAEBECA),
        cloudEdge = Color.Transparent,
        cloudBehind = Color(0xFF8799A7),
        rain = Color(0xFF7CC1F6),
        ice = Color(0xFF9FEAE6),
        snow = Color(0xFFF1F6FA),
        bolt = Color(0xFFFFD05C),
        thermal = listOf(
            Color(0xFFB9BCFA),
            Color(0xFF93BDFB),
            Color(0xFF7FCFEE),
            Color(0xFF8BD6B6),
            Color(0xFFF3D26C),
            Color(0xFFF7AE63),
            Color(0xFFFF9C86),
        ),
        airQuality = listOf(
            Color(0xFF8BD6B6),
            Color(0xFFC3D978),
            Color(0xFFF3D26C),
            Color(0xFFF7AE63),
            Color(0xFFFF9C92),
            Color(0xFFD9ACF0),
        ),
        moonLit = Color(0xFFEFE8D6),
        moonShadow = Color(0xFF45525F),
    )

    fun defaultAtmosphere(darkTheme: Boolean): AtmospherePalette =
        paletteFor(
            atmosphere = WeatherAtmosphere(
                group = WeatherVisualGroup.CLEAR,
                timeOfDay = if (darkTheme) TimeOfDayBucket.NIGHT else TimeOfDayBucket.DAY,
            ),
            darkTheme = darkTheme,
        )

    fun paletteFor(
        atmosphere: WeatherAtmosphere,
        darkTheme: Boolean,
    ): AtmospherePalette {
        val (top, middle, bottom) = if (darkTheme) {
            darkStops(atmosphere.group, atmosphere.timeOfDay)
        } else {
            lightStops(atmosphere.group, atmosphere.timeOfDay)
        }

        return if (darkTheme) {
            AtmospherePalette(
                top = top,
                middle = middle,
                bottom = bottom,
                onBackdropPrimary = DarkPrimaryInk,
                onBackdropSecondary = DarkSecondaryInk,
                accent = DarkPrimaryInk,
                onAccent = Color(0xFF16222D),
                cardSurface = Color(0x16FFFFFF),
                hairline = Color(0x29FFFFFF),
                onCardPrimary = DarkPrimaryInk,
                onCardSecondary = DarkSecondaryInk,
                chartPrimary = DarkWeather.rain,
                chartSecondary = Color(0xFFF7AE63),
                weather = DarkWeather,
            )
        } else {
            AtmospherePalette(
                top = top,
                middle = middle,
                bottom = bottom,
                onBackdropPrimary = LightPrimaryInk,
                onBackdropSecondary = LightSecondaryInk,
                accent = LightPrimaryInk,
                onAccent = Color.White,
                cardSurface = Color(0x85FFFFFF),
                hairline = Color(0x2614202B),
                onCardPrimary = LightPrimaryInk,
                onCardSecondary = LightSecondaryInk,
                chartPrimary = LightWeather.rain,
                chartSecondary = Color(0xFFA34610),
                weather = LightWeather,
            )
        }
    }

    fun alertColors(severityLevel: Int, darkTheme: Boolean): AlertBannerColors = when {
        severityLevel >= 4 && darkTheme -> AlertBannerColors(
            container = Color(0xFF471216),
            border = Color(0xFFCF5C65),
            content = Color(0xFFFFE7E8),
            badge = Color(0xFFFFB3B8),
            onBadge = Color(0xFF3E060B),
        )
        severityLevel >= 4 -> AlertBannerColors(
            container = Color(0xFFFCE6E8),
            border = Color(0xFFC23844),
            content = Color(0xFF4A0A10),
            badge = Color(0xFFA61B29),
            onBadge = Color(0xFFFFFFFF),
        )
        severityLevel == 3 && darkTheme -> AlertBannerColors(
            container = Color(0xFF42220B),
            border = Color(0xFFD98236),
            content = Color(0xFFFFEFE0),
            badge = Color(0xFFFFB878),
            onBadge = Color(0xFF361800),
        )
        severityLevel == 3 -> AlertBannerColors(
            container = Color(0xFFFDF0E2),
            border = Color(0xFFC66A15),
            content = Color(0xFF422003),
            badge = Color(0xFF9E4B00),
            onBadge = Color(0xFFFFFFFF),
        )
        darkTheme -> AlertBannerColors(
            container = Color(0xFF362E09),
            border = Color(0xFFCBB145),
            content = Color(0xFFFCF5D4),
            badge = Color(0xFFF2D66D),
            onBadge = Color(0xFF2B2300),
        )
        else -> AlertBannerColors(
            container = Color(0xFFFCF7DC),
            border = Color(0xFFAD911B),
            content = Color(0xFF352B00),
            badge = Color(0xFF705C00),
            onBadge = Color(0xFFFFFFFF),
        )
    }

    private fun lightStops(
        group: WeatherVisualGroup,
        timeOfDay: TimeOfDayBucket,
    ): Triple<Color, Color, Color> = when (group) {
        WeatherVisualGroup.CLEAR -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFFC8D4F2), Color(0xFFF6DFE8), Color(0xFFFFEED2))
            TimeOfDayBucket.DAY -> Triple(Color(0xFF9DD5FD), Color(0xFFBFE8FE), Color(0xFFF9F4DF))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFFC5C7ED), Color(0xFFEED4E7), Color(0xFFFFE6C8))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFFC0C7E5), Color(0xFFD0D9F0), Color(0xFFE0E9F5))
        }

        WeatherVisualGroup.CLOUDY -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFFD6D2DF), Color(0xFFF1DEDE), Color(0xFFFBECDC))
            TimeOfDayBucket.DAY -> Triple(Color(0xFFC4D4E3), Color(0xFFD6E3EC), Color(0xFFE9F2F4))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFFCFCADC), Color(0xFFEED7E1), Color(0xFFFCE6D8))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFFC2C8D5), Color(0xFFD3DAE4), Color(0xFFE3E9EE))
        }

        WeatherVisualGroup.FOG -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFFE2D9DD), Color(0xFFEEE4DE), Color(0xFFF4EEE4))
            TimeOfDayBucket.DAY -> Triple(Color(0xFFD7DDDF), Color(0xFFE2E7E4), Color(0xFFF1F0E9))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFFDAD1D9), Color(0xFFEADEDC), Color(0xFFF2E9E1))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFFCCD0D3), Color(0xFFD8DDDD), Color(0xFFE8E9E4))
        }

        WeatherVisualGroup.PRECIPITATION -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFFC5CADE), Color(0xFFD0DEEA), Color(0xFFDFEEF2))
            TimeOfDayBucket.DAY -> Triple(Color(0xFFADC7DB), Color(0xFFC2DCE8), Color(0xFFDDEEF3))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFFC4C3DB), Color(0xFFCFDBEA), Color(0xFFDCECF0))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFFB1C4D2), Color(0xFFC4D9E0), Color(0xFFDAE9EB))
        }

        WeatherVisualGroup.STORM -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFFC4C0D7), Color(0xFFD4D2E5), Color(0xFFE8E7D2))
            TimeOfDayBucket.DAY -> Triple(Color(0xFFBEBFD3), Color(0xFFCDD1E2), Color(0xFFE3E9D3))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFFBEBBD3), Color(0xFFD7CEDF), Color(0xFFF0E1D0))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFFBBB9CE), Color(0xFFCDCEDF), Color(0xFFD8E5DA))
        }
    }

    private fun darkStops(
        group: WeatherVisualGroup,
        timeOfDay: TimeOfDayBucket,
    ): Triple<Color, Color, Color> = when (group) {
        WeatherVisualGroup.CLEAR -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFF212647), Color(0xFF3F2B40), Color(0xFF573923))
            TimeOfDayBucket.DAY -> Triple(Color(0xFF0B3460), Color(0xFF0E4063), Color(0xFF244B5F))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFF1A1E3E), Color(0xFF3B2442), Color(0xFF5B3320))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFF10122B), Color(0xFF141C36), Color(0xFF192A41))
        }

        WeatherVisualGroup.CLOUDY -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFF282535), Color(0xFF3D2832), Color(0xFF4A3227))
            TimeOfDayBucket.DAY -> Triple(Color(0xFF273544), Color(0xFF2E3C47), Color(0xFF374349))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFF232132), Color(0xFF382434), Color(0xFF492E26))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFF141A2B), Color(0xFF1A2537), Color(0xFF243243))
        }

        WeatherVisualGroup.FOG -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFF382F33), Color(0xFF403630), Color(0xFF453D33))
            TimeOfDayBucket.DAY -> Triple(Color(0xFF333A3B), Color(0xFF3A403E), Color(0xFF43443C))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFF322B32), Color(0xFF3D312E), Color(0xFF423830))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFF1A1E21), Color(0xFF1F2524), Color(0xFF292A25))
        }

        WeatherVisualGroup.PRECIPITATION -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFF1C2035), Color(0xFF182938), Color(0xFF1D3439))
            TimeOfDayBucket.DAY -> Triple(Color(0xFF152C3E), Color(0xFF193644), Color(0xFF243F46))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFF1D1B32), Color(0xFF182736), Color(0xFF1B3237))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFF0B1824), Color(0xFF0C202B), Color(0xFF112B32))
        }

        WeatherVisualGroup.STORM -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFF1B182D), Color(0xFF222133), Color(0xFF303124))
            TimeOfDayBucket.DAY -> Triple(Color(0xFF212134), Color(0xFF262B3B), Color(0xFF30392E))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFF1B172D), Color(0xFF261E30), Color(0xFF3C2C1D))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFF131123), Color(0xFF171829), Color(0xFF192621))
        }
    }
}
