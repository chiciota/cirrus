package io.github.chiciota.cirrus.background

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import io.github.chiciota.cirrus.MainActivity

/** What the app should show when it is opened from a widget or a notification. */
data class LaunchTarget(
    val placeId: Long,
    val opensAlerts: Boolean = false,
    val updatesLocation: Boolean = false,
) {
    fun toIntent(context: Context): Intent = Intent(context, MainActivity::class.java)
        .setAction(ACTION_OPEN_PLACE)
        // Extras alone do not make two pending intents different, the data does.
        .setData("cirrus://place/$placeId/${if (opensAlerts) "alerts" else "home"}/$updatesLocation".toUri())
        .putExtra(EXTRA_PLACE_ID, placeId)
        .putExtra(EXTRA_ALERTS, opensAlerts)
        .putExtra(EXTRA_LOCATION, updatesLocation)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    fun toPendingIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        toIntent(context),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        private const val ACTION_OPEN_PLACE = "io.github.chiciota.cirrus.action.OPEN_PLACE"
        private const val EXTRA_PLACE_ID = "place_id"
        private const val EXTRA_ALERTS = "opens_alerts"
        private const val EXTRA_LOCATION = "updates_location"

        fun from(intent: Intent?): LaunchTarget? {
            if (intent?.action != ACTION_OPEN_PLACE) return null
            val placeId = intent.getLongExtra(EXTRA_PLACE_ID, 0L).takeIf { it > 0L } ?: return null
            return LaunchTarget(
                placeId = placeId,
                opensAlerts = intent.getBooleanExtra(EXTRA_ALERTS, false),
                updatesLocation = intent.getBooleanExtra(EXTRA_LOCATION, false),
            )
        }
    }
}
