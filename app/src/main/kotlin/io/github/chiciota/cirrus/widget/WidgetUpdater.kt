package io.github.chiciota.cirrus.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    // Some devices, e.g. car screens, have no widgets at all.
    private val manager: AppWidgetManager? get() = AppWidgetManager.getInstance(context)

    fun hasWidgets(): Boolean = RECEIVERS.any { receiver ->
        manager?.getAppWidgetIds(ComponentName(context, receiver))?.isNotEmpty() == true
    }

    suspend fun updateAll() {
        if (hasWidgets()) CirrusWidget().updateAll(context)
    }

    private companion object {
        val RECEIVERS = listOf(CompactWidgetReceiver::class.java, SummaryWidgetReceiver::class.java)
    }
}
