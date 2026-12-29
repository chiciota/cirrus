package io.github.chiciota.cirrus.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.chiciota.cirrus.R

/*
 * One typeface, Roboto Flex, in four cuts of different width: wide and thin for the temperature,
 * slightly wide for titles, normal for text. Its digits all have the same width, so numbers that
 * change do not move the text around them.
 */

/** Digits, minus and degree only. */
val CirrusDisplayFamily = FontFamily(Font(resId = R.font.flex_display, weight = FontWeight.Light))

private val HeadingFamily = FontFamily(
    Font(resId = R.font.flex_heading, weight = FontWeight.Medium),
)

private val TextFamily = FontFamily(
    Font(resId = R.font.flex_regular, weight = FontWeight.Normal),
    Font(resId = R.font.flex_medium, weight = FontWeight.Medium),
)

private fun heading(size: Int, lineHeight: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = HeadingFamily,
    fontWeight = FontWeight.Medium,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking.sp,
)

private fun text(size: Int, lineHeight: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = TextFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking.sp,
)

val CirrusTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = CirrusDisplayFamily,
        fontWeight = FontWeight.Light,
        fontSize = 124.sp,
        // Digits have no descenders; the default line would leave a hole under them.
        lineHeight = 104.sp,
        letterSpacing = (-4).sp,
    ),
    displaySmall = heading(34, 40, -0.3),
    headlineMedium = heading(26, 32, -0.2),
    headlineSmall = heading(23, 30, -0.1),
    titleLarge = heading(20, 26),
    titleMedium = text(16, 22, FontWeight.Medium),
    titleSmall = heading(15, 20),
    bodyLarge = text(16, 23, FontWeight.Normal),
    bodyMedium = text(14, 20, FontWeight.Normal, 0.1),
    bodySmall = text(13, 18, FontWeight.Normal, 0.1),
    labelLarge = text(14, 20, FontWeight.Medium, 0.1),
    labelMedium = text(12, 16, FontWeight.Medium, 0.2),
    labelSmall = text(11, 15, FontWeight.Medium, 0.2),
)
