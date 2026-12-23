package dev.parthsoni.cfwidget.data

/** One Web Analytics site (a Cloudflare RUM site tag with its host pattern cleaned). */
data class Site(val siteTag: String, val host: String) {
    val url: String get() = "https://$host"
}

/** One day of page-load data for one site tag, straight from Cloudflare GraphQL. */
data class DailyRow(
    val siteTag: String,
    val date: String,
    val pageViews: Long,
    val visits: Long,
)

/** Last successful read from Cloudflare. The app only ever shows numbers from here. */
data class Snapshot(
    val sites: List<Site>,
    val rows: List<DailyRow>,
    val fromDate: String,
    val toDate: String,
    val fetchedAtMillis: Long,
)

/** What the card can show. No state ever contains invented numbers. */
sealed interface WidgetUi {
    data object NoToken : WidgetUi
    data object Loading : WidgetUi
    data class Error(val message: String, val snapshot: Snapshot?) : WidgetUi
    data class Ready(val snapshot: Snapshot) : WidgetUi

    companion object {
        fun build(tokenSet: Boolean, snapshot: Snapshot?, lastError: String?): WidgetUi = when {
            !tokenSet -> NoToken
            snapshot != null && lastError == null -> Ready(snapshot)
            snapshot != null -> Error(lastError ?: "Update failed. Showing saved data.", snapshot)
            lastError != null -> Error(lastError, null)
            else -> Loading
        }
    }
}

enum class ErrorKind { NETWORK, API, FORMAT }

class CloudflareException(val kind: ErrorKind, message: String) : Exception(message)

class ApiFormatException(message: String) : Exception(message)

sealed interface RefreshOutcome {
    data object NoToken : RefreshOutcome
    data class Success(val snapshot: Snapshot) : RefreshOutcome
    data class Failure(val kind: ErrorKind, val message: String) : RefreshOutcome
}
