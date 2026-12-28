package io.github.chiciota.cirrus.ui.alerts

import java.io.File
import java.time.Instant
import java.time.ZoneId
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element

class AlertFormatterTest {

    private val bucharest = ZoneId.of("Europe/Bucharest")

    @Test
    fun dayIsDecidedInTheTimeZoneOfThePlace() {
        // 21:30 UTC is 23:30 in Bucharest, so half an hour later it is already tomorrow there.
        val now = "2026-01-10T21:30:00Z"

        assertEquals(AlertDay.TODAY, day("2026-01-10T21:59:59Z", now))
        assertEquals(AlertDay.TOMORROW, day("2026-01-10T22:00:00Z", now))
        assertEquals(AlertDay.TODAY, day("2026-01-10T22:00:00Z", now, ZoneId.of("Europe/London")))
    }

    @Test
    fun shortDayNamesAreUsedOnlyWhileTheyAreUnambiguous() {
        val now = "2026-01-10T10:00:00Z"

        assertEquals(AlertDay.THIS_WEEK, day("2026-01-09T10:00:00Z", now))
        assertEquals(AlertDay.THIS_WEEK, day("2026-01-15T10:00:00Z", now))
        assertEquals(AlertDay.OTHER, day("2026-01-16T10:00:00Z", now))
        assertEquals(AlertDay.OTHER, day("2026-01-04T10:00:00Z", now))
    }

    @Test
    fun everyWarningTextExistsInBothLanguagesWithTheSamePlaceholders() {
        val english = alertStrings("values")
        val romanian = alertStrings("values-ro")

        assertEquals(english.keys, romanian.keys)
        assertEquals(english.mapValues { placeholders(it.value) }, romanian.mapValues { placeholders(it.value) })
    }

    private fun day(moment: String, now: String, zone: ZoneId = bucharest): AlertDay =
        alertDay(Instant.parse(moment).epochSecond, Instant.parse(now).epochSecond, zone)

    private fun alertStrings(folder: String): Map<String, String> {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/$folder/strings.xml")).getElementsByTagName("string")
        return (0 until nodes.length).map { nodes.item(it) as Element }
            .filter { it.getAttribute("name").startsWith("alert") }
            .associate { it.getAttribute("name") to it.textContent }
    }

    private fun placeholders(text: String): List<String> =
        Regex("""%\d\$[sd]""").findAll(text).map { it.value }.sorted().toList()
}
