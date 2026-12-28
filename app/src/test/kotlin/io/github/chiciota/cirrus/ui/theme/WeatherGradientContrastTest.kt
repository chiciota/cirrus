package io.github.chiciota.cirrus.ui.theme

import androidx.compose.ui.graphics.Color
import io.github.chiciota.cirrus.domain.model.TimeOfDayBucket
import io.github.chiciota.cirrus.domain.model.WeatherAtmosphere
import io.github.chiciota.cirrus.domain.model.WeatherVisualGroup
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherGradientContrastTest {

    @Test
    fun allFortyAtmosphereGradientsMeetWcagContrastMinimum() {
        for (darkTheme in listOf(false, true)) {
            for (group in WeatherVisualGroup.entries) {
                for (timeOfDay in TimeOfDayBucket.entries) {
                    val palette = WeatherGradients.paletteFor(
                        atmosphere = WeatherAtmosphere(group, timeOfDay),
                        darkTheme = darkTheme,
                    )
                    val label = "${if (darkTheme) "DARK" else "LIGHT"} $group/$timeOfDay"
                    assertContrast(
                        fg = palette.onAccent,
                        bg = palette.accent,
                        context = "$label text on accent",
                    )
                    val stops = listOf(
                        "top" to palette.top,
                        "middle" to palette.middle,
                        "bottom" to palette.bottom,
                    )

                    for ((stopName, stopColor) in stops) {
                        assertContrast(
                            fg = palette.onBackdropPrimary,
                            bg = stopColor,
                            context = "$label backdrop primary on $stopName",
                        )
                        assertContrast(
                            fg = palette.onBackdropSecondary,
                            bg = stopColor,
                            context = "$label backdrop secondary on $stopName",
                        )
                        assertContrast(
                            fg = palette.accent,
                            bg = stopColor,
                            context = "$label backdrop accent on $stopName",
                        )

                        val compositedCard = compositeOver(palette.cardSurface, stopColor)
                        assertContrast(
                            fg = palette.onCardPrimary,
                            bg = compositedCard,
                            context = "$label card primary over $stopName",
                        )
                        assertContrast(
                            fg = palette.onCardSecondary,
                            bg = compositedCard,
                            context = "$label card secondary over $stopName",
                        )
                        assertContrast(
                            fg = palette.accent,
                            bg = compositedCard,
                            context = "$label card accent over $stopName",
                        )
                        for ((mark, color) in chartMarks(palette)) {
                            assertContrast(
                                fg = color,
                                bg = compositedCard,
                                context = "$label $mark over $stopName",
                                minimum = MIN_GRAPHIC_CONTRAST_RATIO,
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun allAlertBannerColorsMeetWcagContrastMinimum() {
        for (darkTheme in listOf(false, true)) {
            for (level in listOf(2, 3, 4)) {
                val colors = WeatherGradients.alertColors(level, darkTheme)
                val label = "${if (darkTheme) "DARK" else "LIGHT"} alert level $level"
                assertContrast(colors.content, colors.container, "$label body text")
                assertContrast(colors.onBadge, colors.badge, "$label badge text")
            }
        }
    }

    @Test
    fun bundledInterFontsSupportAllRomanianDiacriticsAndTabularNumerals() {
        val requiredChars = "ăâîșțĂÂÎȘȚ°0123456789"
        val fontFiles = listOf(
            "inter_light.ttf",
            "inter_regular.ttf",
            "inter_medium.ttf",
            "inter_semibold.ttf",
        )

        for (name in fontFiles) {
            val bytes = resolveFontFile("src/main/res/font/$name").readBytes()
            val supportedCodePoints = readTrueTypeBmpCodePoints(bytes)
            for (ch in requiredChars) {
                assertTrue(
                    "Font $name is missing glyph for '$ch' (U+${ch.code.toString(16)})",
                    ch.code in supportedCodePoints,
                )
            }
            assertTrue(
                "Font $name is missing OpenType tabular numerals ('tnum') feature",
                bytes.toString(Charsets.ISO_8859_1).contains("tnum"),
            )
        }
    }

    private fun readTrueTypeBmpCodePoints(bytes: ByteArray): Set<Int> {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val numTables = buf.getShort(4).toInt() and 0xFFFF
        var cmapOffset = -1
        for (i in 0 until numTables) {
            val rec = 12 + i * 16
            val tag = String(bytes, rec, 4, Charsets.US_ASCII)
            if (tag == "cmap") {
                cmapOffset = buf.getInt(rec + 8)
                break
            }
        }
        require(cmapOffset >= 0) { "TTF file has no cmap table" }

        val numSubtables = buf.getShort(cmapOffset + 2).toInt() and 0xFFFF
        var format4Offset = -1
        for (i in 0 until numSubtables) {
            val rec = cmapOffset + 4 + i * 8
            val platformId = buf.getShort(rec).toInt() and 0xFFFF
            val encodingId = buf.getShort(rec + 2).toInt() and 0xFFFF
            val subOffset = cmapOffset + buf.getInt(rec + 4)
            val format = buf.getShort(subOffset).toInt() and 0xFFFF
            if (format == 4 && (platformId == 3 && encodingId == 1 || platformId == 0)) {
                format4Offset = subOffset
                break
            }
        }
        require(format4Offset >= 0) { "TTF file has no Unicode BMP cmap format 4 subtable" }

        val segCount = (buf.getShort(format4Offset + 6).toInt() and 0xFFFF) / 2
        val endCodesBase = format4Offset + 14
        val startCodesBase = endCodesBase + segCount * 2 + 2
        val codePoints = HashSet<Int>(1024)
        for (s in 0 until segCount) {
            val start = buf.getShort(startCodesBase + s * 2).toInt() and 0xFFFF
            val end = buf.getShort(endCodesBase + s * 2).toInt() and 0xFFFF
            if (start == 0xFFFF && end == 0xFFFF) continue
            for (cp in start..end) {
                codePoints.add(cp)
            }
        }
        return codePoints
    }

    private fun chartMarks(palette: AtmospherePalette): List<Pair<String, Color>> = listOf(
        "primary chart mark" to palette.chartPrimary,
        "secondary chart mark" to palette.chartSecondary,
    )

    private fun assertContrast(
        fg: Color,
        bg: Color,
        context: String,
        minimum: Double = MIN_CONTRAST_RATIO,
    ) {
        val ratio = wcagContrastRatio(fg, bg)
        assertTrue(
            "Contrast ratio %.2f:1 is below %.1f:1 for %s".format(ratio, minimum, context),
            ratio >= minimum,
        )
    }

    private fun compositeOver(foreground: Color, background: Color): Color {
        val a = foreground.alpha
        val invA = 1f - a
        return Color(
            red = foreground.red * a + background.red * invA,
            green = foreground.green * a + background.green * invA,
            blue = foreground.blue * a + background.blue * invA,
            alpha = 1f,
        )
    }

    private fun wcagContrastRatio(fg: Color, bg: Color): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        fun linearize(channel: Float): Double {
            val c = channel.toDouble()
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)
    }

    private fun resolveFontFile(relativePath: String): File {
        val direct = File(relativePath)
        if (direct.exists()) return direct
        val fromRoot = File("app", relativePath)
        require(fromRoot.exists()) { "Missing font file $relativePath" }
        return fromRoot
    }

    private companion object {
        const val MIN_CONTRAST_RATIO = 4.5

        /** WCAG 1.4.11: lines, bars and other graphics that carry information. */
        const val MIN_GRAPHIC_CONTRAST_RATIO = 3.0
    }
}
