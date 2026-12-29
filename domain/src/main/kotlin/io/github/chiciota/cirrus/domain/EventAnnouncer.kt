package io.github.chiciota.cirrus.domain

import java.time.LocalTime

/** Night hours when only orange and red official warnings may make a sound. */
object QuietHours {
    private val START: LocalTime = LocalTime.of(22, 0)
    private val END: LocalTime = LocalTime.of(7, 0)

    fun contains(time: LocalTime): Boolean = time >= START || time < END
}

/** Something that could be announced now. [payload] is carried through unchanged. */
data class EventCandidate<T>(
    /** Events of different kinds are never the same event, e.g. "RAIN" or "OFFICIAL_WIND". */
    val kind: String,
    /** A higher level is announced again even when a lower one already was. */
    val level: Int,
    val startEpochSeconds: Long,
    val endEpochSeconds: Long,
    /** Forecast times move a little between updates, so nearby times still mean the same event. */
    val toleranceSeconds: Long,
    val breaksQuietHours: Boolean,
    val payload: T,
)

/** An event the user was already told about. */
data class AnnouncedEvent(
    val placeId: Long,
    val kind: String,
    val level: Int,
    val startEpochSeconds: Long,
    val endEpochSeconds: Long,
    /** Identifies the posted notification, so it can be corrected or removed later. */
    val tag: String,
)

data class Announcement<T>(val tag: String, val payload: T)

data class AnnouncementPlan<T>(
    /** New events: post with sound. */
    val announce: List<Announcement<T>>,
    /** Known events with possibly newer details: correct silently, only while still visible. */
    val correct: List<Announcement<T>>,
    /** Known events that are no longer expected. */
    val withdrawTags: List<String>,
    /** What must be remembered once [announce] was posted. */
    val log: List<AnnouncedEvent>,
)

/** Decides what is new, so that every event is announced exactly once. */
object EventAnnouncer {

    private const val KEEP_AFTER_END_SECONDS = 24L * 3_600L

    /** @param checkedKinds kinds for which fresh data was available, even if nothing was found. */
    fun <T> plan(
        placeId: Long,
        candidates: List<EventCandidate<T>>,
        checkedKinds: (String) -> Boolean,
        log: List<AnnouncedEvent>,
        nowEpochSeconds: Long,
        isQuiet: Boolean,
    ): AnnouncementPlan<T> {
        val remembered = log
            .filter { it.endEpochSeconds + KEEP_AFTER_END_SECONDS > nowEpochSeconds }
            .toMutableList()
        val announce = mutableListOf<Announcement<T>>()
        val correct = mutableListOf<Announcement<T>>()
        val expectedTags = mutableSetOf<String>()

        // Most severe first: when two overlap, the notification shows the more serious one.
        for (candidate in candidates.sortedByDescending { it.level }) {
            val known = remembered.filter { it.placeId == placeId && it.isSameEventAs(candidate) }
            val alreadyTold = known.filter { it.level >= candidate.level }.maxByOrNull { it.endEpochSeconds }
            when {
                alreadyTold != null -> {
                    if (expectedTags.add(alreadyTold.tag)) {
                        correct += Announcement(alreadyTold.tag, candidate.payload)
                    }
                    remembered[remembered.indexOf(alreadyTold)] = alreadyTold.extendedBy(candidate)
                }

                isQuiet && !candidate.breaksQuietHours -> expectedTags += known.map { it.tag }

                else -> {
                    // A raised level replaces the notification of the lower one.
                    val tag = known.firstOrNull()?.tag
                        ?: "$placeId-${candidate.kind}-${candidate.startEpochSeconds}"
                    announce += Announcement(tag, candidate.payload)
                    expectedTags += tag
                    remembered -= known.toSet()
                    remembered += AnnouncedEvent(
                        placeId = placeId,
                        kind = candidate.kind,
                        level = candidate.level,
                        startEpochSeconds = candidate.startEpochSeconds,
                        endEpochSeconds = candidate.endEpochSeconds,
                        tag = tag,
                    )
                }
            }
        }

        val withdrawn = remembered
            .filter { it.placeId == placeId && checkedKinds(it.kind) && it.tag !in expectedTags }
            .map { it.tag }
        return AnnouncementPlan(announce, correct, withdrawn, remembered)
    }

    private fun AnnouncedEvent.isSameEventAs(candidate: EventCandidate<*>): Boolean =
        kind == candidate.kind &&
            candidate.startEpochSeconds < endEpochSeconds + candidate.toleranceSeconds &&
            candidate.endEpochSeconds > startEpochSeconds - candidate.toleranceSeconds

    /** Follows an event that lasts longer than first expected, so its later hours are not news. */
    private fun AnnouncedEvent.extendedBy(candidate: EventCandidate<*>): AnnouncedEvent = copy(
        startEpochSeconds = minOf(startEpochSeconds, candidate.startEpochSeconds),
        endEpochSeconds = maxOf(endEpochSeconds, candidate.endEpochSeconds),
    )
}
