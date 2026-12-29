package io.github.chiciota.cirrus.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Shows the morning summary, with a quick download first. */
class MorningSummaryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = runInBackground {
        val entryPoint = BackgroundEntryPoint.from(context)
        val isDone = entryPoint.refresher().run(downloadLimitMillis = DOWNLOAD_LIMIT_MILLIS)
        if (!isDone) entryPoint.scheduler().refreshWhenOnline()
        entryPoint.scheduler().sync(isAfterRun = true)
    }

    private companion object {
        const val DOWNLOAD_LIMIT_MILLIS = 8_000L
    }
}

/** Alarms are lost on restart and on update, and must move when the clock or time zone changes. */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return
        runInBackground { BackgroundEntryPoint.from(context).scheduler().sync() }
    }

    private companion object {
        val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}

private const val RECEIVER_LIMIT_MILLIS = 25_000L

/** Keeps the process alive until [block] ends, within the time Android gives to a receiver. */
internal fun BroadcastReceiver.runInBackground(block: suspend () -> Unit) {
    val pendingResult = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
        try {
            withTimeoutOrNull(RECEIVER_LIMIT_MILLIS) { block() }
        } catch (e: Exception) {
            Log.w("CirrusBackground", "Background step failed", e)
        } finally {
            pendingResult.finish()
        }
    }
}
