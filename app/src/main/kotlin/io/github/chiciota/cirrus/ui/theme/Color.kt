package io.github.chiciota.cirrus.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/*
 * Material's own parts, such as dialogs, the clock and the refresh circle. Like every control in
 * the app they are ink on paper: colour is kept for the weather. Every role is set, because
 * Material fills in violet for the missing ones.
 */

private val Ink = Color(0xFF14202B)
private val InkSoft = Color(0xFF35454F)
private val Paper = Color(0xFFF5F8FA)

internal val CirrusLightColorScheme = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3DEE6),
    onPrimaryContainer = Ink,
    secondary = InkSoft,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9E2E9),
    onSecondaryContainer = Ink,
    tertiary = InkSoft,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD3DEE6),
    onTertiaryContainer = Ink,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFDFE7EC),
    onSurfaceVariant = InkSoft,
    surfaceTint = Ink,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF0F4F7),
    surfaceContainer = Color(0xFFEAF0F4),
    surfaceContainerHigh = Color(0xFFE4EBF0),
    surfaceContainerHighest = Color(0xFFDDE6EC),
    outline = Color(0xFF6B7983),
    outlineVariant = Color(0xFFC2CDD5),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val Night = Color(0xFF16202A)
private val Light = Color(0xFFF3F6F8)
private val LightSoft = Color(0xFFC9D3DB)

internal val CirrusDarkColorScheme = darkColorScheme(
    primary = Light,
    onPrimary = Night,
    primaryContainer = Color(0xFF455462),
    onPrimaryContainer = Light,
    secondary = LightSoft,
    onSecondary = Night,
    secondaryContainer = Color(0xFF3C4A57),
    onSecondaryContainer = Light,
    tertiary = LightSoft,
    onTertiary = Night,
    tertiaryContainer = Color(0xFF455462),
    onTertiaryContainer = Light,
    background = Night,
    onBackground = Light,
    surface = Night,
    onSurface = Light,
    surfaceVariant = Color(0xFF34414D),
    onSurfaceVariant = LightSoft,
    surfaceTint = Light,
    surfaceContainerLowest = Color(0xFF10181F),
    surfaceContainerLow = Color(0xFF1B2630),
    surfaceContainer = Color(0xFF212D38),
    surfaceContainerHigh = Color(0xFF283541),
    surfaceContainerHighest = Color(0xFF34414D),
    outline = Color(0xFF8E9BA6),
    outlineVariant = Color(0xFF45525F),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)
