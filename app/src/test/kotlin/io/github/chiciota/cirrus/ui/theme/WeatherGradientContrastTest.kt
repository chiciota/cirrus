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
import org.junit.Assert.assertEquals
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

                        for ((mark, color) in weatherMarks(palette.weather)) {
                            assertContrast(
                                fg = color,
                                bg = stopColor,
                                context = "$label $mark on $stopName",
                                minimum = MIN_GRAPHIC_CONTRAST_RATIO,
                            )
                        }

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
    fun aHotterTemperatureNeverLooksLikeAColderOne() {
        for (inks in listOf(false, true).map { WeatherGradients.defaultAtmosphere(it).weather }) {
            assertEquals(inks.thermal.first(), ThermalScale.colorAt(-40.0, inks))
            assertEquals(inks.thermal.last(), ThermalScale.colorAt(45.0, inks))
            ThermalScale.CELSIUS.forEachIndexed { index, celsius ->
                assertEquals(inks.thermal[index], ThermalScale.colorAt(celsius, inks))
            }
            val stops = ThermalScale.stopsBetween(-6.0, 11.0, inks).map { it.first }
            assertEquals(stops.sorted(), stops)
            assertEquals(listOf(0f, 1f), listOf(stops.first(), stops.last()))
        }
    }

    @Test
    fun bundledFontsSupportRomanianDiacriticsAndKeepDigitsEquallyWide() {
        val digits = "0123456789"
        val text = "ăâîșțĂÂÎȘȚ°−–·,.:%/$digits"
        val fonts = mapOf(
            "flex_display.ttf" to "$digits°−",
            "flex_heading.ttf" to text,
            "flex_regular.ttf" to text,
            "flex_medium.ttf" to text,
        )
        for ((name, requiredChars) in fonts) {
            val bytes = resolveFontFile("src/main/res/font/$name").readBytes()
            val glyphs = readTrueTypeBmpGlyphs(bytes)
            for (ch in requiredChars) {
                assertTrue(
                    "Font $name is missing glyph for '$ch' (U+${ch.code.toString(16)})",
                    ch.code in glyphs,
                )
            }
            val widths = readTrueTypeAdvanceWidths(bytes)
                .let { all -> digits.map { all[glyphs.getValue(it.code).coerceAtMost(all.lastIndex)] } }
            assertEquals("Digits of $name have different widths", 1, widths.distinct().size)
        }
    }

    private fun tableOffset(buf: ByteBuffer, name: String): Int {
        val numTables = buf.getShort(4).toInt() and 0xFFFF
        val record = (0 until numTables).map { 12 + it * 16 }.firstOrNull { record ->
            String(buf.array(), record, 4, Charsets.US_ASCII) == name
        }
        return buf.getInt(requireNotNull(record) { "TTF file has no $name table" } + 8)
    }

    /** Horizontal advance of every glyph. The last one also holds for all glyphs after it. */
    private fun readTrueTypeAdvanceWidths(bytes: ByteArray): List<Int> {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val count = buf.getShort(tableOffset(buf, "hhea") + 34).toInt() and 0xFFFF
        val metrics = tableOffset(buf, "hmtx")
        return List(count) { buf.getShort(metrics + it * 4).toInt() and 0xFFFF }
    }

    /** Unicode code point to glyph index. */
    private fun readTrueTypeBmpGlyphs(bytes: ByteArray): Map<Int, Int> {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        fun unsigned(offset: Int) = buf.getShort(offset).toInt() and 0xFFFF

        val cmap = tableOffset(buf, "cmap")
        val table = (0 until unsigned(cmap + 2)).map { cmap + 4 + it * 8 }.firstNotNullOfOrNull { record ->
            val platform = unsigned(record)
            val isUnicode = platform == 0 || (platform == 3 && unsigned(record + 2) == 1)
            (cmap + buf.getInt(record + 4)).takeIf { isUnicode && unsigned(it) == 4 }
        }
        requireNotNull(table) { "TTF file has no Unicode BMP cmap format 4 subtable" }

        val segments = unsigned(table + 6) / 2
        val ends = table + 14
        val starts = ends + segments * 2 + 2
        val deltas = starts + segments * 2
        val rangeOffsets = deltas + segments * 2
        val glyphs = HashMap<Int, Int>(1024)
        for (segment in 0 until segments) {
            val start = unsigned(starts + segment * 2)
            val delta = unsigned(deltas + segment * 2)
            val rangeOffset = unsigned(rangeOffsets + segment * 2)
            for (code in start..unsigned(ends + segment * 2)) {
                if (code == 0xFFFF) continue
                val glyph = if (rangeOffset == 0) {
                    (code + delta) and 0xFFFF
                } else {
                    unsigned(rangeOffsets + segment * 2 + rangeOffset + (code - start) * 2)
                        .let { if (it == 0) 0 else (it + delta) and 0xFFFF }
                }
                if (glyph != 0) glyphs[code] = glyph
            }
        }
        return glyphs
    }

    private fun chartMarks(palette: AtmospherePalette): List<Pair<String, Color>> = listOf(
        "primary chart mark" to palette.chartPrimary,
        "secondary chart mark" to palette.chartSecondary,
    ) + palette.weather.airQuality.mapIndexed { index, color -> "air quality level $index" to color }

    /** The parts of an icon that tell one kind of weather from another, by fill or by edge. */
    private fun weatherMarks(inks: WeatherInks): List<Pair<String, Color>> = listOf(
        "sun" to inks.sunEdge.or(inks.sun),
        "moon" to inks.moonEdge.or(inks.moon),
        "cloud" to inks.cloudEdge.or(inks.cloud),
        "rain" to inks.rain,
        "ice" to inks.ice,
        "snow" to inks.snow,
        "bolt" to inks.bolt,
    ) + inks.thermal.mapIndexed { index, color -> "temperature $index" to color }

    private fun Color.or(fill: Color): Color = if (this == Color.Transparent) fill else this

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
