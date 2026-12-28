package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.AlertHazard
import io.github.chiciota.cirrus.domain.model.AlertLevel
import io.github.chiciota.cirrus.domain.model.AlertText
import io.github.chiciota.cirrus.domain.model.WeatherAlert
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertMatcherTest {

    private val wind = alert("wind", AlertHazard.WIND, "2026-01-10T10:00:00Z", "2026-01-10T18:00:00Z")

    @Test
    fun activeWarningIsInForceFromItsFirstSecondUntilItsEnd() {
        assertFalse(match("2026-01-10T09:59:59Z", wind).single().isInForce)
        assertTrue(match("2026-01-10T10:00:00Z", wind).single().isInForce)
        assertTrue(match("2026-01-10T17:59:59Z", wind).single().isInForce)
        assertTrue(match("2026-01-10T18:00:00Z", wind).isEmpty())
    }

    @Test
    fun warningForAnotherCountyOrForAnUnknownCountyIsNotShown() {
        val now = epoch("2026-01-10T12:00:00Z")
        assertTrue(AlertMatcher.match(listOf(wind), "RO322", now).isEmpty())
        assertTrue(AlertMatcher.match(listOf(wind), null, now).isEmpty())
    }

    @Test
    fun simultaneousWarningsAreBothKeptWithTheMostSevereFirst() {
        val redSnowTomorrow = alert(
            "snow", AlertHazard.SNOW_ICE, "2026-01-11T00:00:00Z", "2026-01-11T12:00:00Z", AlertLevel.RED,
        )
        val yellowFogNow = alert("fog", AlertHazard.FOG, "2026-01-10T08:00:00Z", "2026-01-10T18:00:00Z")
        val yellowRainLater = alert("rain", AlertHazard.RAIN, "2026-01-10T15:00:00Z", "2026-01-10T18:00:00Z")

        val ids = match("2026-01-10T12:00:00Z", yellowRainLater, yellowFogNow, redSnowTomorrow)
            .map { it.alert.id }

        assertEquals(listOf("snow", "fog", "rain"), ids)
    }

    @Test
    fun newerBulletinReplacesTheOlderColourForTheSameHours() {
        val older = wind.copy(id = "old", level = AlertLevel.ORANGE, sentEpochSeconds = epoch("2026-01-09T07:33:00Z"))
        val newer = wind.copy(id = "new", level = AlertLevel.YELLOW, sentEpochSeconds = epoch("2026-01-10T07:53:00Z"))

        assertEquals(listOf("new"), match("2026-01-10T12:00:00Z", older, newer).map { it.alert.id })
    }

    @Test
    fun bulletinSentDuringTheEventReplacesOnlyWhatItStillCovers() {
        val older = wind.copy(id = "old", level = AlertLevel.ORANGE)
        val midEvent = epoch("2026-01-10T13:00:00Z")
        val fullRest = older.copy(id = "rest", sentEpochSeconds = midEvent, onsetEpochSeconds = midEvent)
        val endsEarlier = fullRest.copy(id = "short", expiresEpochSeconds = epoch("2026-01-10T15:00:00Z"))

        assertEquals(listOf("rest"), match("2026-01-10T14:00:00Z", older, fullRest).map { it.alert.id })
        assertEquals(setOf("old", "short"), match("2026-01-10T14:00:00Z", older, endsEarlier).map { it.alert.id }.toSet())
    }

    @Test
    fun anotherHazardOrTheSameBulletinNeverReplacesAWarning() {
        val storm = wind.copy(
            id = "storm", hazard = AlertHazard.THUNDERSTORM, sentEpochSeconds = wind.sentEpochSeconds + 86_400L,
        )
        val sameBulletin = wind.copy(id = "wind2", sentEpochSeconds = wind.sentEpochSeconds + 60L)

        assertEquals(3, match("2026-01-10T12:00:00Z", wind, storm, sameBulletin).size)
    }

    @Test
    fun warningWithoutAnEndIsDroppedOneDayAfterItStarts() {
        val open = wind.copy(expiresEpochSeconds = null)

        assertEquals(1, match("2026-01-11T09:59:00Z", open).size)
        assertTrue(match("2026-01-11T10:00:00Z", open).isEmpty())
    }

    @Test
    fun textFallsBackToTheLanguageTheSourceProvides() {
        val romanian = AlertText("ro-RO", null, "Vânt puternic", null)
        val english = AlertText("en-GB", null, "Strong wind", null)
        val emptyEnglish = AlertText("en", "awareness", null, " ")

        assertEquals(english, wind.copy(texts = listOf(romanian, english)).textFor("en"))
        assertEquals(romanian, wind.copy(texts = listOf(romanian, emptyEnglish)).textFor("en"))
        assertNull(wind.copy(texts = listOf(emptyEnglish)).textFor("en"))
    }

    @Test
    fun freshnessRetriesAfterAFailureAndAfterFifteenMinutes() {
        val minute = 60_000L
        assertTrue(AlertFreshness.needsRefresh(null, lastAttemptFailed = false, nowEpochMillis = 0L))
        assertFalse(AlertFreshness.needsRefresh(0L, lastAttemptFailed = false, nowEpochMillis = 14 * minute))
        assertTrue(AlertFreshness.needsRefresh(0L, lastAttemptFailed = false, nowEpochMillis = 15 * minute))
        assertTrue(AlertFreshness.needsRefresh(0L, lastAttemptFailed = true, nowEpochMillis = minute))
        assertTrue(AlertFreshness.needsRefresh(10 * minute, lastAttemptFailed = false, nowEpochMillis = 0L))
    }

    private fun match(now: String, vararg alerts: WeatherAlert) =
        AlertMatcher.match(alerts.toList(), "RO321", epoch(now))

    private fun epoch(iso: String): Long = Instant.parse(iso).epochSecond

    private fun alert(
        id: String,
        hazard: AlertHazard,
        onset: String,
        expires: String,
        level: AlertLevel = AlertLevel.YELLOW,
    ) = WeatherAlert(
        id = id,
        level = level,
        hazard = hazard,
        countyCodes = setOf("RO321", "RO113"),
        onsetEpochSeconds = epoch(onset),
        expiresEpochSeconds = epoch(expires),
        sentEpochSeconds = epoch("2026-01-09T08:00:00Z"),
        senderName = null,
        texts = emptyList(),
    )
}
