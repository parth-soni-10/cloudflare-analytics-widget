package dev.parthsoni.cfwidget.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import dev.parthsoni.cfwidget.data.RefreshScheduler
import dev.parthsoni.cfwidget.data.WidgetStore
import java.util.concurrent.TimeUnit

class CloudflareWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CloudflareWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        RefreshScheduler.ensurePeriodic(context)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        // First placement or a stale cache triggers a real fetch. Fresh data
        // is reused so a simple launcher redraw does not hit the network.
        val store = WidgetStore(context)
        if (store.token.isNotBlank()) {
            val snapshot = store.loadSnapshot()
            val stale = snapshot == null ||
                System.currentTimeMillis() - snapshot.fetchedAtMillis >= TimeUnit.HOURS.toMillis(RefreshScheduler.PERIOD_HOURS)
            if (stale || store.lastError != null) {
                RefreshScheduler.refreshNow(context)
            }
        }
    }
}
