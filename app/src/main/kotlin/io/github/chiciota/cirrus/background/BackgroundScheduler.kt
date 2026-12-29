package io.github.chiciota.cirrus.background

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.chiciota.cirrus.background.notifications.NotificationCenter
import io.github.chiciota.cirrus.data.local.SettingsRepository
import io.github.chiciota.cirrus.widget.WidgetUpdater
import java.time.Duration
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/** Keeps background work running only while something needs it. */
@Singleton
class BackgroundScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val notificationCenter: NotificationCenter,
    private val widgetUpdater: WidgetUpdater,
) {
    private val workManager: WorkManager get() = WorkManager.getInstance(context)

    /**
     * Safe to call at any time: it brings the hourly work and the alarm in line with the settings.
     *
     * @param isAfterRun an update has just ended, so a summary that is still due failed and waits.
     */
    suspend fun sync(isAfterRun: Boolean = false) {
        val isNeeded = settingsRepository.settings.first().background.hasAnyNotification ||
            widgetUpdater.hasWidgets()
        if (isNeeded) {
            workManager.enqueueUniquePeriodicWork(
                HOURLY_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<BackgroundRefreshWorker>(1L, TimeUnit.HOURS).build(),
            )
        } else {
            workManager.cancelUniqueWork(HOURLY_WORK)
            workManager.cancelUniqueWork(ONLINE_WORK)
        }
        scheduleMorningAlarm(if (isAfterRun) MORNING_RETRY_DELAY else Duration.ZERO)
    }

    /** Checks right away, e.g. after the user turned on an alert or added a widget. */
    fun refreshNow() {
        workManager.enqueueUniqueWork(
            NOW_WORK,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<BackgroundRefreshWorker>().build(),
        )
    }

    /** Tries again as soon as there is a connection, instead of waiting for the next hour. */
    fun refreshWhenOnline() {
        workManager.enqueueUniqueWork(
            ONLINE_WORK,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<BackgroundRefreshWorker>()
                .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                .setInitialDelay(ONLINE_RETRY_DELAY_MINUTES, TimeUnit.MINUTES)
                .build(),
        )
    }

    private suspend fun scheduleMorningAlarm(retryDelay: Duration) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val punctual = morningIntent(PUNCTUAL_REQUEST)
        val whileAsleep = morningIntent(ASLEEP_REQUEST)
        val trigger = notificationCenter.nextMorningTrigger(retryDelay)
        if (trigger == null) {
            alarmManager.cancel(punctual)
            alarmManager.cancel(whileAsleep)
            return
        }
        // Neither needs a special permission, and neither is enough alone: the first is at most ten
        // minutes late but waits while the phone is in deep sleep, the second rings during deep
        // sleep but may be up to an hour late. Whichever comes second finds the summary delivered.
        val triggerMillis = trigger.toInstant().toEpochMilli()
        alarmManager.setWindow(AlarmManager.RTC_WAKEUP, triggerMillis, MORNING_WINDOW_MILLIS, punctual)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, whileAsleep)
    }

    private fun morningIntent(requestCode: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        requestCode,
        Intent(context, MorningSummaryReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val HOURLY_WORK = "hourly_refresh"
        const val ONLINE_WORK = "refresh_when_online"
        const val NOW_WORK = "refresh_now"
        const val ONLINE_RETRY_DELAY_MINUTES = 5L
        const val PUNCTUAL_REQUEST = 0
        const val ASLEEP_REQUEST = 1

        /** The shortest window Android accepts from apps without the exact alarm permission. */
        const val MORNING_WINDOW_MILLIS = 10L * 60L * 1_000L
        val MORNING_RETRY_DELAY: Duration = Duration.ofMinutes(15)
    }
}
