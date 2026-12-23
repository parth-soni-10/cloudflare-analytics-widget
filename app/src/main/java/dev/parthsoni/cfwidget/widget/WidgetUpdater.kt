package dev.parthsoni.cfwidget.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import kotlinx.coroutines.CancellationException

/** Redraws every placed card from the saved state. Makes no network call. */
object WidgetUpdater {
    suspend fun updateAll(context: Context) {
        val app = context.applicationContext
        val manager = GlanceAppWidgetManager(app)
        val ids = manager.getGlanceIds(CloudflareWidget::class.java)
        for (id in ids) {
            try {
                CloudflareWidget().update(app, id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The card may have been removed between listing and updating.
            }
        }
    }
}
