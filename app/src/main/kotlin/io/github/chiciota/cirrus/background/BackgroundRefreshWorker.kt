package io.github.chiciota.cirrus.background

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/** Runs about once an hour while a widget or a notification needs fresh data. */
class BackgroundRefreshWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val entryPoint = BackgroundEntryPoint.from(applicationContext)
        // Without internet the run still moves the widget to the current hour.
        if (!entryPoint.refresher().run()) entryPoint.scheduler().refreshWhenOnline()
        entryPoint.scheduler().sync(isAfterRun = true)
        return Result.success()
    }
}
