package io.github.chiciota.cirrus.data.remote.meteoalarm

import io.github.chiciota.cirrus.domain.AlertMatcher
import io.github.chiciota.cirrus.domain.CountyLocator
import io.github.chiciota.cirrus.domain.model.AlertHazard
import io.github.chiciota.cirrus.domain.model.AlertLevel
import java.time.Instant
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MeteoalarmMapperTest {

    private val counties = CountyLocator.default().countyNames
    private val july = romaniaArchive("meteoalarm_romania_archive_20250725.xml")

    /** Moment when the July 2025 copy of the feed was generated. */
    private val julyNow = epoch("2025-07-25T17:05:18Z")

    // region Real JSON messages (Bulgaria uses the same NUTS3 area codes as Romania)

    @Test
    fun readsLevelHazardTimesAndBothLanguagesFromRealJson() {
        val mapped = MeteoalarmMapper.map(meteoalarmFixture("meteoalarm_bulgaria.json"), setOf("BG424"))

        val snow = mapped.alerts.single { it.hazard == AlertHazard.SNOW_ICE }
        assertEquals(AlertLevel.YELLOW, snow.level)
        assertEquals(setOf("BG424"), snow.countyCodes)
        assertEquals(epoch("2026-12-24T06:00:01Z"), snow.onsetEpochSeconds)
        assertEquals(epoch("2026-12-24T22:00:00Z"), snow.expiresEpochSeconds)
        assertEquals("NIMH", snow.senderName)
        assertEquals(listOf("bg", "en-GB"), snow.texts.map { it.languageTag })
        assertTrue(requireNotNull(snow.textFor("en")?.description).contains("25-30 mm"))
        assertTrue(mapped.unreadableIds.isEmpty())
    }

    @Test
    fun greenMessagesAreNotWarnings() {
        val feed = meteoalarmFixture("meteoalarm_bulgaria.json")
        val all = feed.warnings.flatMap { it.alert.info }.flatMap { it.area }.flatMap { it.geocode }
            .mapNotNull { it.value }.toSet()

        assertEquals(4, feed.warnings.size)
        assertEquals(3, MeteoalarmMapper.map(feed, all).alerts.size)
    }

    @Test
    fun allClearIsNeverShownEvenWhenItKeepsAWarningColour() {
        val german = meteoalarmFixture("meteoalarm_germany_all_clear.json")
        val codes = german.warnings.flatMap { it.alert.info }.flatMap { it.area }.flatMap { it.geocode }
            .mapNotNull { it.value }.toSet()
        assertTrue(codes.isNotEmpty())
        assertTrue(MeteoalarmMapper.map(german, codes).alerts.isEmpty())

        val croatian = MeteoalarmMapper.map(meteoalarmFixture("meteoalarm_croatia.json"), setOf("HR031"))
        assertFalse(croatian.alerts.any { it.id.contains("green") })
        assertEquals(AlertHazard.RAIN, croatian.alerts.single().hazard)
    }

    @Test
    fun realUpdateRemovesTheMessageItRefersTo() {
        val messages = meteoalarmFixture("meteoalarm_ukraine_update.json").warnings.map { it.alert }
        val replaced = MeteoalarmMapper.replacedIds(messages)

        assertTrue(messages.first().identifier in replaced)
        assertFalse(messages.last().identifier in replaced)
    }

    @Test
    fun anEmptyRomanianFeedMeansNoWarningsButAMissingListIsAnError() {
        val live = meteoalarmFixture("meteoalarm_romania_empty.json")
        assertTrue(MeteoalarmMapper.map(live, counties.keys).alerts.isEmpty())

        assertThrows(SerializationException::class.java) {
            meteoalarmTestJson.decodeFromString<MeteoalarmFeedDto>("{}")
        }
        assertThrows(SerializationException::class.java) {
            meteoalarmTestJson.decodeFromString<MeteoalarmFeedDto>("""{"warnings":null}""")
        }
    }

    @Test
    fun unknownAreasAreIgnoredAndReported() {
        val mapped = MeteoalarmMapper.map(meteoalarmFixture("meteoalarm_bulgaria.json"), counties.keys)

        assertTrue(mapped.alerts.isEmpty())
        assertTrue("BG424" in mapped.unknownAreaCodes)
        assertTrue(mapped.unreadableIds.isEmpty())
    }

    // endregion

    // region Real Romanian warnings, July 2025 and January 2026

    @Test
    fun everyRomanianAreaCodeIsAKnownCountyWithTheSameName() {
        val areas = july.warnings.flatMap { it.alert.info }.flatMap { it.area }
            .associate { requireNotNull(it.geocode.single().value) to it.areaDesc }

        assertEquals(counties, areas)
        assertTrue(MeteoalarmMapper.map(july, counties.keys).unknownAreaCodes.isEmpty())
    }

    @Test
    fun levelInsideTheRomanianEventTextAgreesWithTheCapSeverity() {
        val bySeverity = july.warnings.map { it.alert }.associate { alert ->
            val level = MeteoalarmMapper.map(MeteoalarmFeedDto(listOf(MeteoalarmWarningDto(alert))), counties.keys)
                .alerts.single().level
            alert.info.single().severity to level
        }

        assertEquals(
            mapOf("Moderate" to AlertLevel.YELLOW, "Severe" to AlertLevel.ORANGE, "Extreme" to AlertLevel.RED),
            bySeverity,
        )
    }

    @Test
    fun bucharestHadAnOrangeHeatWarningInForceAndARedOneForTheNextDay() {
        val matches = AlertMatcher.match(julyAlerts(), "RO321", julyNow)

        assertEquals(listOf(AlertLevel.RED to false, AlertLevel.ORANGE to true), matches.map { it.alert.level to it.isInForce })
        assertTrue(matches.all { it.alert.hazard == AlertHazard.HIGH_TEMPERATURE })
        assertEquals(epoch("2025-07-26T07:00:00Z"), matches.first().alert.onsetEpochSeconds)
    }

    @Test
    fun newerRomanianBulletinDecidesTheColour() {
        // The bulletin of 24 July said orange for Arad and yellow for Constanța; a day later it was
        // the other way around, and the feed still contained both.
        fun inForce(code: String) = AlertMatcher.match(julyAlerts(), code, julyNow).filter { it.isInForce }
            .map { it.alert.level }

        assertEquals(listOf(AlertLevel.YELLOW), inForce("RO421"))
        assertEquals(listOf(AlertLevel.ORANGE), inForce("RO223"))
    }

    @Test
    fun expiredRomanianWarningStillInTheFeedIsNotShown() {
        // Copy from 23 January 2026; the cold warning had ended the day before.
        val alerts = MeteoalarmMapper.map(
            romaniaArchive("meteoalarm_romania_archive_20260123.xml"),
            counties.keys,
        ).alerts

        assertEquals(1, alerts.size)
        assertTrue("RO113" in alerts.single().countyCodes)
        assertTrue(AlertMatcher.match(alerts, "RO113", epoch("2026-01-23T22:05:07Z")).isEmpty())
        assertEquals(1, AlertMatcher.match(alerts, "RO113", epoch("2026-01-22T07:59:00Z")).size)
    }

    @Test
    fun cancelledWarningDisappears() {
        // No service had a "Cancel" message online, so a real warning is cancelled the CAP 1.2 way.
        val red = july.warnings.map { it.alert }.single { it.info.single().severity == "Extreme" }
        val cancel = red.copy(
            identifier = "${red.identifier}.cancel",
            msgType = "Cancel",
            sent = "2025-07-25T16:00:00+00:00",
            references = "sender,${red.identifier},${red.sent}",
        )
        val alerts = MeteoalarmMapper.map(
            MeteoalarmFeedDto(july.warnings + MeteoalarmWarningDto(cancel)),
            counties.keys,
        ).alerts

        assertEquals(
            listOf(AlertLevel.ORANGE),
            AlertMatcher.match(alerts, "RO321", julyNow).map { it.alert.level },
        )
    }

    @Test
    fun aWarningWithoutAReadableTimeMakesTheFeedIncomplete() {
        val broken = july.warnings.first().alert.let { alert ->
            alert.copy(
                sent = "soon",
                info = alert.info.map { it.copy(onset = null, effective = "later") },
            )
        }
        val mapped = MeteoalarmMapper.map(MeteoalarmFeedDto(listOf(MeteoalarmWarningDto(broken))), counties.keys)

        assertTrue(mapped.alerts.isEmpty())
        assertEquals(listOf(broken.identifier), mapped.unreadableIds)
    }

    @Test
    fun exercisesAreNotShown() {
        val drill = july.warnings.map { it.copy(alert = it.alert.copy(status = "Exercise")) }

        assertTrue(MeteoalarmMapper.map(MeteoalarmFeedDto(drill), counties.keys).alerts.isEmpty())
    }

    // endregion

    private fun julyAlerts() = MeteoalarmMapper.map(july, counties.keys).alerts

    private fun epoch(iso: String): Long = Instant.parse(iso).epochSecond
}
