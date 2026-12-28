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
    val accent: Color,
    val onAccent: Color,
    val cardSurface: Color,
    val cardBorder: Color,
    val onCardPrimary: Color,
    val onCardSecondary: Color,
    /** Chart marks only. The pair stays distinguishable with colour-vision deficiencies. */
    val chartPrimary: Color,
    val chartSecondary: Color,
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
 * Every text and accent color is calibrated for WCAG AA (>= 4.5:1) contrast against every stop.
 */
object WeatherGradients {

    private val LightPrimaryInk = Color(0xFF0E1822)
    private val LightSecondaryInk = Color(0xFF263746)
    private val LightAccent = Color(0xFF0E4B73)
    private val LightOnAccent = Color.White
    private val LightCardSurface = Color(0xE0FFFFFF)
    private val LightCardBorder = Color(0x220E1822)
    private val LightChartPrimary = Color(0xFF1F6FA8)
    private val LightChartSecondary = Color(0xFFB8611A)
    private val LightMoonLit = Color(0xFFF6EBCF)
    private val LightMoonShadow = Color(0xFF4A5B6B)

    private val DarkPrimaryInk = Color(0xFFF0F5FA)
    private val DarkSecondaryInk = Color(0xFFBDCCD9)
    private val DarkAccent = Color(0xFF8CCCF7)
    private val DarkOnAccent = Color(0xFF0A141E)
    private val DarkCardSurface = Color(0xC7141F2B)
    private val DarkCardBorder = Color(0x26DCEAF7)
    private val DarkChartPrimary = Color(0xFF4A96D6)
    private val DarkChartSecondary = Color(0xFFD08340)
    private val DarkMoonLit = Color(0xFFE6EBF0)
    private val DarkMoonShadow = Color(0xFF3B4856)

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
                accent = DarkAccent,
                onAccent = DarkOnAccent,
                cardSurface = DarkCardSurface,
                cardBorder = DarkCardBorder,
                onCardPrimary = DarkPrimaryInk,
                onCardSecondary = DarkSecondaryInk,
                chartPrimary = DarkChartPrimary,
                chartSecondary = DarkChartSecondary,
                moonLit = DarkMoonLit,
                moonShadow = DarkMoonShadow,
            )
        } else {
            AtmospherePalette(
                top = top,
                middle = middle,
                bottom = bottom,
                onBackdropPrimary = LightPrimaryInk,
                onBackdropSecondary = LightSecondaryInk,
                accent = LightAccent,
                onAccent = LightOnAccent,
                cardSurface = LightCardSurface,
                cardBorder = LightCardBorder,
                onCardPrimary = LightPrimaryInk,
                onCardSecondary = LightSecondaryInk,
                chartPrimary = LightChartPrimary,
                chartSecondary = LightChartSecondary,
                moonLit = LightMoonLit,
                moonShadow = LightMoonShadow,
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
            TimeOfDayBucket.DAWN -> Triple(Color(0xFFF6D9C7), Color(0xFFDFEBFA), Color(0xFFF6F9FC))
            TimeOfDayBucket.DAY -> Triple(Color(0xFFC2DFF9), Color(0xFFE0EFFB), Color(0xFFF6F9FC))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFFF2D1C9), Color(0xFFDDDFF2), Color(0xFFF5F7FB))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFFCBD8EA), Color(0xFFE1E9F4), Color(0xFFF4F7FB))
        }

        WeatherVisualGroup.CLOUDY -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFFEAD9D2), Color(0xFFE1E7EF), Color(0xFFF5F7FA))
            TimeOfDayBucket.DAY -> Triple(Color(0xFFD0DCE8), Color(0xFFE5ECF3), Color(0xFFF6F8FB))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFFE3D3D8), Color(0xFFDFE4EE), Color(0xFFF4F6FA))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFFCBD4E0), Color(0xFFE0E6EE), Color(0xFFF3F6F9))
        }

        WeatherVisualGroup.FOG -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFFE6DED9), Color(0xFFEAECEB), Color(0xFFF6F7F7))
            TimeOfDayBucket.DAY -> Triple(Color(0xFFD7DFE4), Color(0xFFE9EEF0), Color(0xFFF6F8F9))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFFDFD7DA), Color(0xFFE6E8EC), Color(0xFFF5F6F8))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFFCFD6DC), Color(0xFFE3E7EC), Color(0xFFF4F6F8))
        }

        WeatherVisualGroup.PRECIPITATION -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFFD5D4DF), Color(0xFFDFE6EE), Color(0xFFF3F6FA))
            TimeOfDayBucket.DAY -> Triple(Color(0xFFC4D5E5), Color(0xFFDDE7F0), Color(0xFFF3F7FA))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFFD3CFE0), Color(0xFFDFE4EE), Color(0xFFF3F5F9))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFFC4CFDD), Color(0xFFDBE2EC), Color(0xFFF2F5F9))
        }

        WeatherVisualGroup.STORM -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFFCECCD9), Color(0xFFDDDDE8), Color(0xFFF2F4F8))
            TimeOfDayBucket.DAY -> Triple(Color(0xFFC2CDDA), Color(0xFFD9E1EB), Color(0xFFF1F5F9))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFFCDC8DA), Color(0xFFDDDCE8), Color(0xFFF2F3F8))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFFC3CBD8), Color(0xFFD8DFE9), Color(0xFFF1F4F8))
        }
    }

    private fun darkStops(
        group: WeatherVisualGroup,
        timeOfDay: TimeOfDayBucket,
    ): Triple<Color, Color, Color> = when (group) {
        WeatherVisualGroup.CLEAR -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFF2F2333), Color(0xFF1A2434), Color(0xFF0E141C))
            TimeOfDayBucket.DAY -> Triple(Color(0xFF16324E), Color(0xFF132436), Color(0xFF0D151E))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFF332231), Color(0xFF1A2233), Color(0xFF0E131B))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFF0D1B2E), Color(0xFF0F1826), Color(0xFF0A1018))
        }

        WeatherVisualGroup.CLOUDY -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFF2B252E), Color(0xFF1B222C), Color(0xFF10151C))
            TimeOfDayBucket.DAY -> Triple(Color(0xFF212D3A), Color(0xFF18222C), Color(0xFF0F151C))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFF2C232D), Color(0xFF1B202B), Color(0xFF10141B))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFF17202B), Color(0xFF131A23), Color(0xFF0C1118))
        }

        WeatherVisualGroup.FOG -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFF2A282B), Color(0xFF1F2429), Color(0xFF12161B))
            TimeOfDayBucket.DAY -> Triple(Color(0xFF252E34), Color(0xFF1C242A), Color(0xFF11171C))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFF2A262C), Color(0xFF1D2228), Color(0xFF11151A))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFF1C2329), Color(0xFF161C22), Color(0xFF0E1318))
        }

        WeatherVisualGroup.PRECIPITATION -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFF242434), Color(0xFF16202E), Color(0xFF0D141D))
            TimeOfDayBucket.DAY -> Triple(Color(0xFF1A2B3D), Color(0xFF142130), Color(0xFF0C141D))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFF232234), Color(0xFF151F2D), Color(0xFF0D131C))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFF121E2D), Color(0xFF0F1824), Color(0xFF0A1018))
        }

        WeatherVisualGroup.STORM -> when (timeOfDay) {
            TimeOfDayBucket.DAWN -> Triple(Color(0xFF241F30), Color(0xFF171A26), Color(0xFF0D1018))
            TimeOfDayBucket.DAY -> Triple(Color(0xFF1C2230), Color(0xFF141924), Color(0xFF0B0F17))
            TimeOfDayBucket.DUSK -> Triple(Color(0xFF251E2E), Color(0xFF171925), Color(0xFF0C1017))
            TimeOfDayBucket.NIGHT -> Triple(Color(0xFF131724), Color(0xFF0E131D), Color(0xFF090C14))
        }
    }
}
