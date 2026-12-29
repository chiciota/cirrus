package io.github.chiciota.cirrus.background.notifications

import io.github.chiciota.cirrus.data.local.SettingsRepository
import io.github.chiciota.cirrus.data.repository.AlertRepository
import io.github.chiciota.cirrus.data.repository.PlaceRepository
import io.github.chiciota.cirrus.data.repository.WeatherRepository
import io.github.chiciota.cirrus.domain.AlertMatcher
import io.github.chiciota.cirrus.domain.BackgroundPlaceSelector
import io.github.chiciota.cirrus.domain.CountyLocator
import io.github.chiciota.cirrus.domain.EventAnnouncer
import io.github.chiciota.cirrus.domain.EventCandidate
import io.github.chiciota.cirrus.domain.MorningSchedule
import io.github.chiciota.cirrus.domain.QuietHours
import io.github.chiciota.cirrus.domain.ThresholdRules
import io.github.chiciota.cirrus.domain.model.AlertLevel
import io.github.chiciota.cirrus.domain.model.PlaceAlert
import io.github.chiciota.cirrus.domain.model.ThresholdKind
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.withoutOutdatedCurrent
import java.time.Clock
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The phone's own time zone, which decides quiet hours and the time of the morning summary. */
fun interface PhoneZone {
    fun current(): ZoneId
}

/** Decides from the data stored in Room what to notify about. It never uses the network. */
@Singleton
class NotificationCenter @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val placeRepository: PlaceRepository,
    private val weatherRepository: WeatherRepository,
    private val alertRepository: AlertRepository,
    private val countyLocator: CountyLocator,
    private val log: NotificationLogStore,
    private val poster: NotificationPoster,
    private val contentFactory: NotificationContentFactory,
    private val clock: Clock,
    private val phoneZone: PhoneZone,
) {
    /** The hourly work and the morning alarm can run at the same moment. */
    private val lock = Mutex()

    /** Announces rain, frost, wind and official warnings that were not announced yet. */
    suspend fun announceEvents() = lock.withLock {
        val snapshot = loadSnapshot() ?: return@withLock
        val background = snapshot.scope.settings.background
        val now = snapshot.scope.nowEpochSeconds

        val forecast = snapshot.forecast?.takeIf {
            background.hasThresholdAlerts && it.isYoungerThan(THRESHOLD_MAX_AGE_SECONDS, now) &&
                poster.canPost(CirrusChannel.THRESHOLDS)
        }
        val thresholdCandidates = forecast
            ?.let { ThresholdRules.detect(it.hourly, background, now) }
            .orEmpty()
            .map { event ->
                EventCandidate(
                    kind = event.kind.name,
                    level = 0,
                    startEpochSeconds = event.startEpochSeconds,
                    endEpochSeconds = event.endEpochSeconds,
                    toleranceSeconds = ThresholdRules.MERGE_GAP_SECONDS,
                    breaksQuietHours = false,
                    payload = contentFactory.threshold(event, snapshot.scope),
                )
            }

        val checksOfficial = background.areOfficialWarningsOn && snapshot.hasAlertFeed &&
            poster.canPost(CirrusChannel.OFFICIAL)
        val officialCandidates = if (checksOfficial) {
            snapshot.alerts.map { it.toCandidate(snapshot.scope) }
        } else {
            emptyList()
        }

        val checkedThresholds = if (forecast == null) {
            emptySet()
        } else {
            buildSet {
                if (background.isRainAlertOn) add(ThresholdKind.RAIN.name)
                if (background.isFrostAlertOn) add(ThresholdKind.FROST.name)
                if (background.isWindAlertOn) add(ThresholdKind.WIND.name)
            }
        }
        val plan = EventAnnouncer.plan(
            placeId = snapshot.scope.place.id,
            candidates = thresholdCandidates + officialCandidates,
            checkedKinds = { kind ->
                kind in checkedThresholds ||
                    (checksOfficial && !snapshot.isAlertFeedUnavailable && kind.startsWith(OFFICIAL_PREFIX))
            },
            log = log.announcedEvents(),
            nowEpochSeconds = now,
            isQuiet = QuietHours.contains(localNow().toLocalTime()),
        )
        plan.withdrawTags.forEach(poster::cancel)
        plan.correct.forEach { poster.correctIfVisible(it.tag, it.payload) }
        plan.announce.forEach { poster.post(it.tag, it.payload) }
        log.saveAnnouncedEvents(plan.log)
    }

    /** @return `false` when the summary is due but there is no usable forecast yet. */
    suspend fun deliverMorningSummaryIfDue(): Boolean = lock.withLock {
        val background = settingsRepository.settings.first().background
        val localNow = localNow()
        val isDue = background.isMorningSummaryOn &&
            MorningSchedule.isDue(localNow, background.morningMinuteOfDay, log.lastMorningDay())
        if (!isDue) return@withLock true

        val snapshot = loadSnapshot()
        if (snapshot == null || !poster.canPost(CirrusChannel.MORNING)) {
            // Nothing can be shown this morning, so the alarm must not keep trying.
            log.setLastMorningDay(localNow.toLocalDate())
            return@withLock true
        }
        val now = snapshot.scope.nowEpochSeconds
        val forecast = snapshot.forecast
            ?.takeIf { it.isYoungerThan(MORNING_MAX_AGE_SECONDS, now) }
            ?: return@withLock false
        poster.post(
            tag = MORNING_TAG,
            content = contentFactory.morning(
                forecast = forecast.withoutOutdatedCurrent(now),
                alerts = snapshot.alerts,
                isOutdated = !forecast.isYoungerThan(MORNING_FRESH_SECONDS, now),
                scope = snapshot.scope,
            ),
        )
        log.setLastMorningDay(localNow.toLocalDate())
        true
    }

    /**
     * The next moment the morning alarm should ring, or `null` while the summary is off.
     *
     * @param retryDelay how long to wait before a summary that is due but could not be shown.
     */
    suspend fun nextMorningTrigger(retryDelay: Duration): ZonedDateTime? {
        val background = settingsRepository.settings.first().background
        if (!background.isMorningSummaryOn) return null
        val now = localNow()
        val trigger = MorningSchedule.nextTrigger(now, background.morningMinuteOfDay, log.lastMorningDay())
        // The delay is only for a summary that is already due. One that is planned keeps its time.
        return if (trigger.isAfter(now)) trigger else now.plus(retryDelay)
    }

    /** Called when the user turns the summary on or moves it, before the new choice is saved. */
    suspend fun onMorningTimeChosen(minuteOfDay: Int) {
        log.setLastMorningDay(MorningSchedule.handledDayAfterChange(localNow(), minuteOfDay))
    }

    private fun localNow(): ZonedDateTime = clock.instant().atZone(phoneZone.current())

    private suspend fun loadSnapshot(): Snapshot? {
        val settings = settingsRepository.settings.first()
        val place = BackgroundPlaceSelector.select(
            places = placeRepository.getPlaces(),
            fixedPlaceId = settings.background.fixedPlaceId,
        ) ?: return null
        val now = clock.instant().epochSecond
        val forecast = weatherRepository.observeForecast(place.id).first()
        val feed = place.countyCode?.let { alertRepository.observeFeed().first() }
        return Snapshot(
            scope = NotificationScope(
                place = place,
                zone = forecast?.zoneOrNull() ?: phoneZone.current(),
                settings = settings,
                nowEpochSeconds = now,
                countyName = place.countyCode?.let(countyLocator.countyNames::get),
            ),
            forecast = forecast,
            alerts = AlertMatcher.match(feed?.alerts.orEmpty(), place.countyCode, now),
            hasAlertFeed = feed != null,
            isAlertFeedUnavailable = feed?.isUnavailable ?: true,
        )
    }

    private class Snapshot(
        val scope: NotificationScope,
        val forecast: WeatherForecast?,
        val alerts: List<PlaceAlert>,
        val hasAlertFeed: Boolean,
        val isAlertFeedUnavailable: Boolean,
    )

    private fun PlaceAlert.toCandidate(scope: NotificationScope) = EventCandidate(
        kind = OFFICIAL_PREFIX + alert.hazard.name,
        level = alert.level.code,
        startEpochSeconds = alert.onsetEpochSeconds,
        endEpochSeconds = alert.expiresEpochSeconds ?: (alert.onsetEpochSeconds + DAY_SECONDS),
        toleranceSeconds = 0L,
        breaksQuietHours = alert.level != AlertLevel.YELLOW,
        payload = contentFactory.official(this, scope),
    )

    private fun WeatherForecast.isYoungerThan(seconds: Long, now: Long): Boolean =
        now - fetchedAtEpochMillis / 1_000L < seconds

    private fun WeatherForecast.zoneOrNull(): ZoneId? = runCatching { ZoneId.of(timezone) }.getOrNull()

    private companion object {
        const val OFFICIAL_PREFIX = "OFFICIAL_"
        const val MORNING_TAG = "morning"
        const val DAY_SECONDS = 24L * 3_600L

        /** An older forecast is too uncertain to interrupt somebody with. */
        const val THRESHOLD_MAX_AGE_SECONDS = 6L * 3_600L

        /** After a night in airplane mode, last evening's forecast is still worth reading. */
        const val MORNING_MAX_AGE_SECONDS = 12L * 3_600L
        const val MORNING_FRESH_SECONDS = 2L * 3_600L
    }
}
