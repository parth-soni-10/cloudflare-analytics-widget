package dev.parthsoni.cfwidget.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import dev.parthsoni.cfwidget.data.WidgetNav
import dev.parthsoni.cfwidget.data.WidgetPage
import dev.parthsoni.cfwidget.data.WidgetRepository
import dev.parthsoni.cfwidget.data.WidgetStore

val KEY_PAGE = ActionParameters.Key<String>("cfw_page")
val KEY_LIST = ActionParameters.Key<String>("cfw_list")

/** Moves the tapped card to a page (and a slice of the site list). */
class NavAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext
        val store = WidgetStore(app)
        val page = WidgetPage.fromIndex(parameters[KEY_PAGE]?.toIntOrNull() ?: WidgetPage.TODAY.index)
        val listPage = (parameters[KEY_LIST]?.toIntOrNull() ?: 0).coerceAtLeast(0)
        val siteCount = store.loadSnapshot()?.sites?.size ?: 0
        val nav = WidgetNav(page, listPage).clamped(siteCount, 1)
        store.saveNav(glanceId.toString(), nav)
        CloudflareWidget().update(app, glanceId)
    }
}

/** The refresh glyph on the card: fetch now, then redraw every card. */
class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        WidgetRepository.refresh(context.applicationContext)
    }
}
