package dev.parthsoni.cfwidget.data

import android.content.Context
import dev.parthsoni.cfwidget.widget.WidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One place that fetches Cloudflare data and stores the result. Only a
 * successful read replaces the saved snapshot; a failure stores a plain
 * message so the card never shows invented numbers.
 */
object WidgetRepository {
    private val mutex = Mutex()

    suspend fun refresh(context: Context): RefreshOutcome {
        val app = context.applicationContext
        return mutex.withLock {
            val store = WidgetStore(app)
            val token = store.token
            if (token.isBlank()) {
                store.lastError = null
                WidgetUpdater.updateAll(app)
                return@withLock RefreshOutcome.NoToken
            }
            try {
                val result = CloudflareClient().fetchAll(token, store.accountId)
                val snapshot = Snapshot(
                    sites = result.sites,
                    rows = result.rows,
                    fromDate = result.fromDate,
                    toDate = result.toDate,
                    fetchedAtMillis = System.currentTimeMillis(),
                )
                store.saveSnapshot(snapshot)
                store.accountId = result.accountId
                val selected = store.selectedTag
                if (selected == null || result.sites.none { it.siteTag == selected }) {
                    store.selectedTag = result.sites.firstOrNull()?.siteTag
                }
                store.lastError = null
                WidgetUpdater.updateAll(app)
                RefreshOutcome.Success(snapshot)
            } catch (e: CancellationException) {
                throw e
            } catch (e: CloudflareException) {
                val message = e.message ?: "Cloudflare request failed."
                store.lastError = message
                WidgetUpdater.updateAll(app)
                RefreshOutcome.Failure(e.kind, message)
            } catch (e: Exception) {
                val message = "Update failed. Check your connection and token."
                store.lastError = message
                WidgetUpdater.updateAll(app)
                RefreshOutcome.Failure(ErrorKind.API, message)
            }
        }
    }
}
