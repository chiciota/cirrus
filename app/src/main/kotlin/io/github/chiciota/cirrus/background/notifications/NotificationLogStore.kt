package io.github.chiciota.cirrus.background.notifications

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.chiciota.cirrus.di.NotificationLog
import io.github.chiciota.cirrus.domain.AnnouncedEvent
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Remembers what was announced, so a restart of the app or the phone never repeats it. */
@Singleton
class NotificationLogStore @Inject constructor(
    @NotificationLog private val dataStore: DataStore<Preferences>,
    private val json: Json,
) {
    suspend fun announcedEvents(): List<AnnouncedEvent> {
        val stored = dataStore.data.first()[KEY_EVENTS] ?: return emptyList()
        return try {
            json.decodeFromString<List<StoredEvent>>(stored).map { it.toDomain() }
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    suspend fun saveAnnouncedEvents(events: List<AnnouncedEvent>) {
        dataStore.edit { it[KEY_EVENTS] = json.encodeToString(events.map(::StoredEvent)) }
    }

    /** The last day whose morning summary was shown or deliberately skipped. */
    suspend fun lastMorningDay(): LocalDate? =
        dataStore.data.first()[KEY_MORNING_DAY]?.let(LocalDate::ofEpochDay)

    suspend fun setLastMorningDay(day: LocalDate) {
        dataStore.edit { it[KEY_MORNING_DAY] = day.toEpochDay() }
    }

    private companion object {
        val KEY_EVENTS = stringPreferencesKey("announced_events")
        val KEY_MORNING_DAY = longPreferencesKey("last_morning_day")
    }
}

@Serializable
private data class StoredEvent(
    val place: Long,
    val kind: String,
    val level: Int,
    val start: Long,
    val end: Long,
    val tag: String,
) {
    constructor(event: AnnouncedEvent) : this(
        place = event.placeId,
        kind = event.kind,
        level = event.level,
        start = event.startEpochSeconds,
        end = event.endEpochSeconds,
        tag = event.tag,
    )

    fun toDomain() = AnnouncedEvent(
        placeId = place,
        kind = kind,
        level = level,
        startEpochSeconds = start,
        endEpochSeconds = end,
        tag = tag,
    )
}
