package io.github.chiciota.cirrus.background.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.background.LaunchTarget
import io.github.chiciota.cirrus.data.local.AppLocaleManager
import io.github.chiciota.cirrus.domain.model.AppLanguage
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** Channels the user can silence one by one in the system settings. */
enum class CirrusChannel(
    val id: String,
    @StringRes val nameRes: Int,
    @StringRes val descriptionRes: Int,
    val importance: Int,
) {
    MORNING(
        "morning_summary",
        R.string.channel_morning,
        R.string.channel_morning_desc,
        NotificationManager.IMPORTANCE_DEFAULT,
    ),
    THRESHOLDS(
        "weather_alerts",
        R.string.channel_thresholds,
        R.string.channel_thresholds_desc,
        NotificationManager.IMPORTANCE_DEFAULT,
    ),
    OFFICIAL(
        "official_warnings",
        R.string.channel_official,
        R.string.channel_official_desc,
        NotificationManager.IMPORTANCE_HIGH,
    ),
}

data class NotificationContent(
    val channel: CirrusChannel,
    val title: String,
    val text: String,
    /** Shown when the notification is expanded. */
    val expandedText: String,
    val target: LaunchTarget,
    /** The notification removes itself at this moment, when it would no longer be true. */
    val expiresAtEpochSeconds: Long,
    val accentArgb: Int? = null,
)

interface NotificationPoster {
    /** `false` while the user has blocked the app or this channel. */
    fun canPost(channel: CirrusChannel): Boolean

    fun post(tag: String, content: NotificationContent)

    /** Changes the text of a notification that is still on screen, without any sound. */
    fun correctIfVisible(tag: String, content: NotificationContent)

    fun cancel(tag: String)
}

@Singleton
class AndroidNotificationPoster @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock,
) : NotificationPoster {

    private val manager = NotificationManagerCompat.from(context)

    /** Safe to call again: names follow the app language, choices made by the user are kept. */
    fun ensureChannels(language: AppLanguage = AppLocaleManager.getSavedLanguage(context)) {
        val localized = AppLocaleManager.localizedContext(context, language)
        manager.createNotificationChannels(
            CirrusChannel.entries.map { channel ->
                NotificationChannel(channel.id, localized.getString(channel.nameRes), channel.importance)
                    .apply { description = localized.getString(channel.descriptionRes) }
            },
        )
    }

    override fun canPost(channel: CirrusChannel): Boolean {
        if (!hasPermission() || !manager.areNotificationsEnabled()) return false
        return manager.getNotificationChannel(channel.id)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    override fun post(tag: String, content: NotificationContent) = notify(tag, content, isSilent = false)

    override fun correctIfVisible(tag: String, content: NotificationContent) {
        if (manager.activeNotifications.any { it.tag == tag && it.id == NOTIFICATION_ID }) {
            notify(tag, content, isSilent = true)
        }
    }

    override fun cancel(tag: String) = manager.cancel(tag, NOTIFICATION_ID)

    private fun notify(tag: String, content: NotificationContent, isSilent: Boolean) {
        if (!hasPermission()) return
        ensureChannels()
        val remainingMillis = content.expiresAtEpochSeconds * 1_000L - clock.millis()
        if (remainingMillis <= 0L) return
        val notification = NotificationCompat.Builder(context, content.channel.id)
            .setSmallIcon(
                if (content.channel == CirrusChannel.OFFICIAL) {
                    R.drawable.ic_notification_warning
                } else {
                    R.drawable.ic_notification_weather
                },
            )
            .setContentTitle(content.title)
            .setContentText(content.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content.expandedText))
            .setContentIntent(content.target.toPendingIntent(context))
            .setAutoCancel(true)
            .setSilent(isSilent)
            .setOnlyAlertOnce(isSilent)
            .setTimeoutAfter(remainingMillis)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .apply { content.accentArgb?.let(::setColor) }
            .build()
        try {
            manager.notify(tag, NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // The permission was withdrawn between the check and the call.
        }
    }

    private fun hasPermission(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

    private companion object {
        const val NOTIFICATION_ID = 1
    }
}
