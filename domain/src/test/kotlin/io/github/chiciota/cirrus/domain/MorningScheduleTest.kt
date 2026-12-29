package io.github.chiciota.cirrus.domain

import java.time.LocalDate
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MorningScheduleTest {

    private val seven = 7 * 60
    private val yesterday = LocalDate.of(2026, 12, 27)
    private val today = LocalDate.of(2026, 12, 28)

    @Test
    fun beforeTheChosenTimeTheAlarmIsForToday() {
        assertEquals(time("2026-12-28T07:00"), next("2026-12-28T06:59", yesterday))
        assertFalse(MorningSchedule.isDue(time("2026-12-28T06:59"), seven, yesterday))
    }

    @Test
    fun lateAlarmIsStillDeliveredWhenTheAppStartsFirst() {
        // Another part of the app starts at 07:03, before the delayed alarm: nothing may be lost.
        assertEquals(time("2026-12-28T07:03"), next("2026-12-28T07:03", yesterday))
        assertTrue(MorningSchedule.isDue(time("2026-12-28T07:03"), seven, yesterday))
    }

    @Test
    fun handledMorningMovesTheAlarmToTomorrow() {
        assertEquals(time("2026-12-29T07:00"), next("2026-12-28T07:03", today))
        assertFalse(MorningSchedule.isDue(time("2026-12-28T07:03"), seven, today))
    }

    @Test
    fun phoneSwitchedOnTooLateSkipsTheMorning() {
        assertTrue(MorningSchedule.isDue(time("2026-12-28T10:59"), seven, yesterday))
        assertEquals(time("2026-12-29T07:00"), next("2026-12-28T11:00", yesterday))
    }

    @Test
    fun choosingATimeThatAlreadyPassedStartsTomorrow() {
        val noon = time("2026-12-28T12:00")
        val justAfter = time("2026-12-28T07:05")

        assertEquals(today, MorningSchedule.handledDayAfterChange(noon, seven))
        assertEquals(time("2026-12-29T07:00"), next("2026-12-28T07:05", MorningSchedule.handledDayAfterChange(justAfter, seven)))
        val early = time("2026-12-28T05:00")
        assertEquals(time("2026-12-28T07:00"), next("2026-12-28T05:00", MorningSchedule.handledDayAfterChange(early, seven)))
    }

    @Test
    fun localTimeIsKeptWhenTheClockChanges() {
        // Romania moves the clock forward on 28 March 2027 at 03:00.
        val next = MorningSchedule.nextTrigger(time("2027-03-27T12:00"), seven, LocalDate.of(2027, 3, 27))

        assertEquals(time("2027-03-28T07:00"), next)
        assertEquals(18, java.time.Duration.between(time("2027-03-27T12:00"), next).toHours())
    }

    private fun next(now: String, handled: LocalDate?) =
        MorningSchedule.nextTrigger(time(now), seven, handled)

    private fun time(local: String): ZonedDateTime =
        java.time.LocalDateTime.parse(local).atZone(java.time.ZoneId.of("Europe/Bucharest"))
}
