package io.github.chiciota.cirrus.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import io.github.chiciota.cirrus.background.BackgroundEntryPoint
import io.github.chiciota.cirrus.background.runInBackground

/** Starts the hourly work with the first widget and stops it after the last one is removed. */
abstract class CirrusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CirrusWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        runInBackground {
            val scheduler = BackgroundEntryPoint.from(context).scheduler()
            scheduler.sync()
            scheduler.refreshNow()
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        runInBackground { BackgroundEntryPoint.from(context).scheduler().sync() }
    }
}

class CompactWidgetReceiver : CirrusWidgetReceiver()

class SummaryWidgetReceiver : CirrusWidgetReceiver()
