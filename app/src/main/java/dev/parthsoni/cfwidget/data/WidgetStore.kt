package dev.parthsoni.cfwidget.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Private app storage. The Cloudflare token lives only here (SharedPreferences
 * in the app's private directory) and backup is disabled in the manifest, so
 * it is never copied off the device by Android backup.
 */
class WidgetStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var token: String
        get() = prefs.getString(KEY_TOKEN, "").orEmpty()
        set(value) {
            prefs.edit().putString(KEY_TOKEN, value.trim()).apply()
        }

    var accountId: String?
        get() = prefs.getString(KEY_ACCOUNT, null)?.takeIf { it.isNotBlank() }
        set(value) {
            prefs.edit().putString(KEY_ACCOUNT, value).apply()
        }

    var selectedTag: String?
        get() = prefs.getString(KEY_SELECTED, null)?.takeIf { it.isNotBlank() }
        set(value) {
            prefs.edit().putString(KEY_SELECTED, value).apply()
        }

    /** Message from the last failed refresh, or null when the last refresh worked. */
    var lastError: String?
        get() = prefs.getString(KEY_ERROR, null)?.takeIf { it.isNotBlank() }
        set(value) {
            prefs.edit().putString(KEY_ERROR, value).apply()
        }

    fun saveSnapshot(snapshot: Snapshot) {
        prefs.edit().putString(KEY_SNAPSHOT, SnapshotCodec.encode(snapshot)).apply()
    }

    fun loadSnapshot(): Snapshot? = SnapshotCodec.decode(prefs.getString(KEY_SNAPSHOT, null))

    fun navFor(widgetKey: String): WidgetNav {
        val page = WidgetPage.fromIndex(prefs.getInt(pageKey(widgetKey), WidgetPage.TODAY.index))
        val listPage = prefs.getInt(listKey(widgetKey), 0).coerceAtLeast(0)
        return WidgetNav(page, listPage)
    }

    fun saveNav(widgetKey: String, nav: WidgetNav) {
        prefs.edit()
            .putInt(pageKey(widgetKey), nav.page.index)
            .putInt(listKey(widgetKey), nav.listPage.coerceAtLeast(0))
            .apply()
    }

    /** Removes the token and every cached Cloudflare value. */
    fun clearEverything() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_ACCOUNT)
            .remove(KEY_SELECTED)
            .remove(KEY_SNAPSHOT)
            .remove(KEY_ERROR)
            .apply()
    }

    private fun pageKey(widgetKey: String) = "page_$widgetKey"
    private fun listKey(widgetKey: String) = "list_$widgetKey"

    companion object {
        const val PREFS = "cf_widget_private"
        private const val KEY_TOKEN = "cloudflare_token"
        private const val KEY_ACCOUNT = "account_id"
        private const val KEY_SELECTED = "selected_site_tag"
        private const val KEY_SNAPSHOT = "snapshot_json"
        private const val KEY_ERROR = "last_error"
    }
}
