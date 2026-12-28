package io.github.chiciota.cirrus.data.remote.meteoalarm

import io.github.chiciota.cirrus.data.local.dao.AlertFeedDao
import io.github.chiciota.cirrus.data.local.entity.AlertFeedEntity
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import org.w3c.dom.Element

val meteoalarmTestJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
}

fun fixtureText(name: String): String = requireNotNull(
    MeteoalarmApi::class.java.classLoader?.getResourceAsStream("fixtures/$name"),
) { "Missing fixture $name" }.bufferedReader().use { it.readText() }

/** Real messages downloaded from feeds.meteoalarm.org on 2026-12-28, cut to a few per country. */
fun meteoalarmFixture(name: String): MeteoalarmFeedDto =
    meteoalarmTestJson.decodeFromString(fixtureText(name))

/**
 * Real Romanian warnings. The JSON feed was never archived with content, only the Atom version of
 * the same messages (web.archive.org), so its values are copied into the JSON structure. Atom has
 * one entry per county; entries of the same message are joined again.
 */
fun romaniaArchive(name: String): MeteoalarmFeedDto {
    val document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(fixtureText(name).byteInputStream())
    val nodes = document.getElementsByTagName("entry")
    val entries = (0 until nodes.length).map { nodes.item(it) as Element }
    fun Element.text(tag: String): String = getElementsByTagName(tag).item(0).textContent.trim()

    return MeteoalarmFeedDto(
        entries.groupBy { it.text("cap:identifier") }.map { (identifier, areas) ->
            val first = areas.first()
            MeteoalarmWarningDto(
                alert = CapAlertDto(
                    identifier = identifier,
                    sent = first.text("cap:sent"),
                    status = first.text("cap:status"),
                    msgType = first.text("cap:message_type"),
                    info = listOf(
                        CapInfoDto(
                            event = first.text("cap:event"),
                            severity = first.text("cap:severity"),
                            effective = first.text("cap:effective"),
                            onset = first.text("cap:onset"),
                            expires = first.text("cap:expires"),
                            area = areas.map { area ->
                                CapAreaDto(
                                    areaDesc = area.text("cap:areaDesc"),
                                    geocode = listOf(CapValueDto(area.text("valueName"), area.text("value"))),
                                )
                            },
                        ),
                    ),
                ),
            )
        },
    )
}

class FakeMeteoalarmApi(
    var reply: () -> MeteoalarmFeedDto = { MeteoalarmFeedDto(emptyList()) },
) : MeteoalarmApi {
    var calls = 0

    override suspend fun getRomaniaWarnings(): MeteoalarmFeedDto {
        calls++
        return reply()
    }
}

class InMemoryAlertFeedDao : AlertFeedDao {
    private val feeds = MutableStateFlow<Map<String, AlertFeedEntity>>(emptyMap())

    override fun observe(countryCode: String): Flow<AlertFeedEntity?> = feeds.map { it[countryCode] }
    override suspend fun get(countryCode: String): AlertFeedEntity? = feeds.value[countryCode]
    override suspend fun upsert(feed: AlertFeedEntity) {
        feeds.value = feeds.value + (feed.countryCode to feed)
    }
}
