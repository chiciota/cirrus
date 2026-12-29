package io.github.chiciota.cirrus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarPlaybackTest {

    @Test
    fun theNewestFrameLoadsFirstAndTheRestGoBackInTime() {
        assertEquals(listOf(3, 2, 1, 0), loadingOrder(frameCount = 4, selected = 3))
    }

    @Test
    fun aFrameTheUserPickedJumpsTheQueue() {
        assertEquals(listOf(1, 3, 2, 0), loadingOrder(frameCount = 4, selected = 1))
    }

    @Test
    fun playbackSkipsFramesThatAreNotLoadedAndLoops() {
        val loaded = setOf(1, 2, 4)

        assertEquals(1, RadarPlayback.nextToPlay(5, selected = 4, isLoaded = loaded::contains))
        assertEquals(2, RadarPlayback.nextToPlay(5, selected = 1, isLoaded = loaded::contains))
        assertEquals(4, RadarPlayback.nextToPlay(5, selected = 2, isLoaded = loaded::contains))
    }

    @Test
    fun playbackStaysPutWhileNothingElseIsLoaded() {
        assertEquals(4, RadarPlayback.nextToPlay(5, selected = 4, isLoaded = { it == 4 }))
        assertEquals(4, RadarPlayback.nextToPlay(5, selected = 4, isLoaded = { false }))
    }

    @Test
    fun theNewestFrameIsHeldLonger() {
        assertTrue(RadarPlayback.holdMillis(4, 5) > RadarPlayback.holdMillis(3, 5))
    }

    private fun loadingOrder(frameCount: Int, selected: Int): List<Int> {
        val settled = mutableListOf<Int>()
        while (true) {
            settled += RadarPlayback.nextToLoad(frameCount, selected, settled::contains) ?: break
        }
        assertNull(RadarPlayback.nextToLoad(frameCount, selected, settled::contains))
        return settled
    }
}
