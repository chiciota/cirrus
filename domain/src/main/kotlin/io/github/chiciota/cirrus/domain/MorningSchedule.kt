package io.github.chiciota.cirrus.domain

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** When the morning summary is due. Works on local time, so it follows the phone's time zone. */
object MorningSchedule {

    /** A phone switched on later than this no longer gets the summary of that morning. */
    private val LATEST_DELAY: Duration = Duration.ofHours(4)

    fun isDue(now: ZonedDateTime, minuteOfDay: Int, lastHandledDay: LocalDate?): Boolean {
        val today = now.toLocalDate()
        if (lastHandledDay != null && !lastHandledDay.isBefore(today)) return false
        val planned = plannedOn(today, minuteOfDay, now)
        return !now.isBefore(planned) && now.isBefore(planned.plus(LATEST_DELAY))
    }

    /** The next moment to wake up: now, when today's summary is late but still useful. */
    fun nextTrigger(now: ZonedDateTime, minuteOfDay: Int, lastHandledDay: LocalDate?): ZonedDateTime {
        if (isDue(now, minuteOfDay, lastHandledDay)) return now
        val today = now.toLocalDate()
        val plannedToday = plannedOn(today, minuteOfDay, now)
        val isTodayOpen = lastHandledDay == null || lastHandledDay.isBefore(today)
        return if (isTodayOpen && now.isBefore(plannedToday)) {
            plannedToday
        } else {
            plannedOn(today.plusDays(1), minuteOfDay, now)
        }
    }

    /**
     * Day to treat as already handled after the user switches the summary on or moves its time, so
     * that choosing 07:00 at noon does not notify immediately.
     */
    fun handledDayAfterChange(now: ZonedDateTime, minuteOfDay: Int): LocalDate {
        val today = now.toLocalDate()
        return if (now.isBefore(plannedOn(today, minuteOfDay, now))) today.minusDays(1) else today
    }

    private fun plannedOn(day: LocalDate, minuteOfDay: Int, now: ZonedDateTime): ZonedDateTime =
        day.atTime(LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)).atZone(now.zone)
}
