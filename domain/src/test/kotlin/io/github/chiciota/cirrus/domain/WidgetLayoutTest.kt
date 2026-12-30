package io.github.chiciota.cirrus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetLayoutTest {

    @Test
    fun tinyOneByOneUsesMiniWithoutCity() {
        val spec = WidgetLayout.choose(widthDp = 64f, heightDp = 56f)
        assertEquals(WidgetLayoutMode.MINI, spec.mode)
        assertFalse(spec.showCity)
        assertFalse(spec.showHours)
    }

    @Test
    fun tallOneByOneShowsCity() {
        val spec = WidgetLayout.choose(widthDp = 96f, heightDp = 80f)
        assertEquals(WidgetLayoutMode.MINI, spec.mode)
        assertTrue(spec.showCity)
    }

    @Test
    fun classicTwoByOneUsesCompact() {
        val spec = WidgetLayout.choose(widthDp = 150f, heightDp = 68f)
        assertEquals(WidgetLayoutMode.COMPACT, spec.mode)
        assertTrue(spec.showCity)
        assertFalse(spec.showHours)
    }

    @Test
    fun twoByTwoUsesSquareWithSummary() {
        val spec = WidgetLayout.choose(widthDp = 160f, heightDp = 140f)
        assertEquals(WidgetLayoutMode.SQUARE, spec.mode)
        assertTrue(spec.showCity)
        assertEquals(2, spec.summaryMaxLines)
        assertFalse(spec.showHours)
    }

    @Test
    fun wideOneRowLauncherBannerUsesStrip() {
        val shortStrip = WidgetLayout.choose(widthDp = 300f, heightDp = 60f)
        assertEquals(WidgetLayoutMode.STRIP, shortStrip.mode)
        assertEquals(1, shortStrip.summaryMaxLines)
        assertFalse(shortStrip.showHours)

        val tallerStrip = WidgetLayout.choose(widthDp = 320f, heightDp = 80f)
        assertEquals(WidgetLayoutMode.STRIP, tallerStrip.mode)
        assertEquals(2, tallerStrip.summaryMaxLines)
    }

    @Test
    fun fourByTwoUsesSummaryAndAddsHoursWhenTallEnough() {
        val compactSummary = WidgetLayout.choose(widthDp = 280f, heightDp = 110f)
        assertEquals(WidgetLayoutMode.SUMMARY, compactSummary.mode)
        assertFalse(compactSummary.showHours)
        assertFalse(compactSummary.isTall)
        assertEquals(2, compactSummary.summaryMaxLines)

        val withHours = WidgetLayout.choose(widthDp = 300f, heightDp = 150f)
        assertEquals(WidgetLayoutMode.SUMMARY, withHours.mode)
        assertTrue(withHours.showHours)
        assertFalse(withHours.isTall)

        val tall = WidgetLayout.choose(widthDp = 320f, heightDp = 210f)
        assertEquals(WidgetLayoutMode.SUMMARY, tall.mode)
        assertTrue(tall.showHours)
        assertTrue(tall.isTall)
        assertEquals(3, tall.summaryMaxLines)
    }
}
