package io.github.chiciota.cirrus.domain

import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EventAnnouncerTest {

    private val hour = 3_600L
    private var log = emptyList<AnnouncedEvent>()

    @Test
    fun quietHoursLastFromTenInTheEveningToSevenInTheMorning() {
        assertFalse(QuietHours.contains(LocalTime.of(21, 59)))
        assertTrue(QuietHours.contains(LocalTime.of(22, 0)))
        assertTrue(QuietHours.contains(LocalTime.MIDNIGHT))
        assertTrue(QuietHours.contains(LocalTime.of(6, 59)))
        assertFalse(QuietHours.contains(LocalTime.of(7, 0)))
    }

    @Test
    fun sameEventIsAnnouncedOnceEvenWhenTheForecastMovesIt() {
        assertEquals(listOf("rain at 10"), announce(0, rain(10, 12)))
        assertEquals(emptyList<String>(), announce(1, rain(10, 12)))
        assertEquals(emptyList<String>(), announce(2, rain(12, 15)))
        // The event grew to 15:00, so its continuation is still the same rain.
        assertEquals(emptyList<String>(), announce(3, rain(17, 20)))
    }

    @Test
    fun laterEventIsAnnouncedAgain() {
        announce(0, rain(3, 5))

        assertEquals(listOf("rain at 12"), announce(4, rain(12, 14)))
        assertEquals(emptyList<String>(), announce(5, rain(12, 14)))
    }

    @Test
    fun forecastThatFlickersDoesNotRepeatTheAnnouncementButRemovesTheNotification() {
        announce(0, rain(6, 8))
        val gone = plan(1)
        assertEquals(1, gone.withdrawTags.size)
        log = gone.log

        assertEquals(emptyList<String>(), announce(2, rain(6, 8)))
    }

    @Test
    fun nothingIsRemovedWhenTheSourceCouldNotBeRead() {
        announce(0, rain(6, 8))

        assertTrue(plan(1, checked = false).withdrawTags.isEmpty())
    }

    @Test
    fun quietHoursHoldTheEventUntilMorning() {
        assertEquals(emptyList<String>(), announce(0, rain(2, 12), isQuiet = true))
        assertEquals(listOf("rain at 2"), announce(6, rain(2, 12)))
    }

    @Test
    fun orangeWarningBreaksQuietHoursAndYellowWaits() {
        assertEquals(emptyList<String>(), announce(0, wind(2, 5, 12), isQuiet = true))
        assertEquals(listOf("wind level 3"), announce(1, wind(3, 5, 12), isQuiet = true))
    }

    @Test
    fun raisedLevelIsAnnouncedInPlaceOfTheOldOneAndALoweredLevelStaysSilent() {
        announce(0, wind(2, 5, 12))
        val yellowTag = log.single().tag

        val raised = plan(1, wind(3, 5, 12))
        assertEquals(yellowTag, raised.announce.single().tag)
        log = raised.log
        assertEquals(1, log.size)

        val lowered = plan(2, wind(2, 5, 12))
        assertTrue(lowered.announce.isEmpty())
        assertEquals("the visible notification must show the new colour", "wind level 2", lowered.correct.single().payload)
    }

    @Test
    fun overlappingLevelsOfOneHazardShowTheMoreSevereOne() {
        assertEquals(listOf("wind level 3"), announce(0, wind(2, 4, 20), wind(3, 8, 14)))

        val later = plan(1, wind(2, 4, 20), wind(3, 8, 14))
        assertTrue(later.announce.isEmpty())
        assertEquals(listOf("wind level 3"), later.correct.map { it.payload })
    }

    @Test
    fun officialWarningsForConsecutiveDaysAreSeparateEvents() {
        assertEquals(listOf("wind level 2"), announce(0, wind(2, 5, 12)))
        assertEquals(listOf("wind level 2"), announce(1, wind(2, 5, 12), wind(2, 12, 24)))
        assertEquals(emptyList<String>(), announce(2, wind(2, 5, 12), wind(2, 12, 24)))
    }

    @Test
    fun placesAndKindsAreIndependent() {
        announce(0, rain(5, 8))

        assertEquals(1, plan(1, wind(2, 5, 8)).announce.size)
        val elsewhere = plan(1, rain(5, 8), placeId = 2L)
        assertEquals(1, elsewhere.announce.size)
        assertTrue(elsewhere.withdrawTags.isEmpty())
    }

    @Test
    fun oldEventsAreForgotten() {
        announce(0, rain(1, 2))

        assertEquals(1, plan(25).log.size)
        assertTrue(plan(27).log.isEmpty())
    }

    private fun announce(atHour: Int, vararg events: EventCandidate<String>, isQuiet: Boolean = false): List<String> {
        val plan = plan(atHour, *events, isQuiet = isQuiet)
        log = plan.log
        return plan.announce.map { it.payload }
    }

    private fun plan(
        atHour: Int,
        vararg events: EventCandidate<String>,
        isQuiet: Boolean = false,
        checked: Boolean = true,
        placeId: Long = 1L,
    ) = EventAnnouncer.plan(placeId, events.toList(), { checked }, log, atHour * hour, isQuiet)

    private fun rain(from: Int, until: Int) = EventCandidate(
        kind = "RAIN",
        level = 0,
        startEpochSeconds = from * hour,
        endEpochSeconds = until * hour,
        toleranceSeconds = ThresholdRules.MERGE_GAP_SECONDS,
        breaksQuietHours = false,
        payload = "rain at $from",
    )

    private fun wind(level: Int, from: Int, until: Int) = EventCandidate(
        kind = "OFFICIAL_WIND",
        level = level,
        startEpochSeconds = from * hour,
        endEpochSeconds = until * hour,
        toleranceSeconds = 0L,
        breaksQuietHours = level >= 3,
        payload = "wind level $level",
    )
}
