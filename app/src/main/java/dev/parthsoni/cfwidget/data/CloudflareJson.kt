package dev.parthsoni.cfwidget.data

import org.json.JSONException
import org.json.JSONObject

/**
 * Pure JSON parsing for the three Cloudflare responses this app reads:
 * account list, Web Analytics site list, and the RUM page-load GraphQL query.
 * Every value comes from the response; a missing or negative number is an
 * error, never a zero.
 */
object CloudflareJson {
    private val DATE = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    /** "(contenttrackerdashboard.pages.dev)$" becomes "contenttrackerdashboard.pages.dev". */
    fun cleanHost(pattern: String): String {
        var host = pattern.trim()
        if (host.startsWith("^")) host = host.substring(1)
        if (host.endsWith("$")) host = host.dropLast(1)
        if (host.startsWith("(") && host.endsWith(")")) host = host.substring(1, host.length - 1)
        return host.trim()
    }

    fun parseAccounts(body: String): List<String> {
        val root = parseObject(body)
        requireSuccess(root, body)
        val result = root.optJSONArray("result")
            ?: throw ApiFormatException("Cloudflare accounts response has no result list.")
        val ids = ArrayList<String>()
        for (i in 0 until result.length()) {
            val entry = result.optJSONObject(i)
                ?: throw ApiFormatException("Cloudflare accounts response has a bad entry.")
            val id = entry.optString("id", "").trim()
            if (id.isNotEmpty()) ids.add(id)
        }
        if (ids.isEmpty()) throw ApiFormatException("No Cloudflare account found for this token.")
        return ids
    }

    fun parseSites(body: String): List<Site> {
        val root = parseObject(body)
        requireSuccess(root, body)
        val result = root.optJSONArray("result")
            ?: throw ApiFormatException("Cloudflare site list has no result list.")
        val sites = ArrayList<Site>()
        for (i in 0 until result.length()) {
            val entry = result.optJSONObject(i)
                ?: throw ApiFormatException("Cloudflare site list has a bad entry.")
            val tag = entry.optString("site_tag", "").trim()
            val host = cleanHost(entry.optString("host", ""))
            if (tag.isEmpty() || host.isEmpty()) {
                throw ApiFormatException("Cloudflare site list entry is missing its tag or host.")
            }
            sites.add(Site(tag, host))
        }
        return sites.distinctBy { it.siteTag }
    }

    /** Returns GraphQL error messages, if the response carries any. */
    fun graphQlErrors(body: String): List<String> {
        val root = parseObject(body)
        val errors = root.optJSONArray("errors") ?: return emptyList()
        val messages = ArrayList<String>()
        for (i in 0 until errors.length()) {
            val message = errors.optJSONObject(i)?.optString("message", "").orEmpty().trim()
            if (message.isNotEmpty()) messages.add(message)
        }
        return messages
    }

    /**
     * Reads count (page views) and sum.visits per date and siteTag from the
     * rumPageloadEventsAdaptiveGroups dataset. Cloudflare's RUM dataset has no
     * click field, so none is read or invented here.
     */
    fun parseRows(body: String): List<DailyRow> {
        val root = parseObject(body)
        val errors = graphQlErrors(body)
        if (errors.isNotEmpty()) {
            throw ApiFormatException("Cloudflare API error: ${errors.first().take(140)}")
        }
        val data = root.optJSONObject("data")
            ?: throw ApiFormatException("Cloudflare GraphQL response has no data.")
        val viewer = data.optJSONObject("viewer")
            ?: throw ApiFormatException("Cloudflare GraphQL response has no viewer.")
        val accounts = viewer.optJSONArray("accounts")
            ?: throw ApiFormatException("Cloudflare GraphQL response has no accounts.")
        if (accounts.length() == 0) {
            throw ApiFormatException("This token cannot read analytics for the account.")
        }
        val account = accounts.optJSONObject(0)
            ?: throw ApiFormatException("Cloudflare GraphQL response has a bad account entry.")
        val groups = account.optJSONArray("rumPageloadEventsAdaptiveGroups")
            ?: throw ApiFormatException("Cloudflare GraphQL response has no analytics rows.")

        val rows = ArrayList<DailyRow>()
        for (i in 0 until groups.length()) {
            val group = groups.optJSONObject(i)
                ?: throw ApiFormatException("Cloudflare returned a bad analytics row.")
            if (!group.has("count") || group.isNull("count")) {
                throw ApiFormatException("Cloudflare analytics row has no page view count.")
            }
            val pageViews = group.optLong("count", -1L)
            val sum = group.optJSONObject("sum")
            val visits = if (sum != null && sum.has("visits") && !sum.isNull("visits")) {
                sum.optLong("visits", -1L)
            } else {
                -1L
            }
            val dimensions = group.optJSONObject("dimensions")
            val date = dimensions?.optString("date", "").orEmpty()
            val siteTag = dimensions?.optString("siteTag", "").orEmpty()
            if (pageViews < 0 || visits < 0) {
                throw ApiFormatException("Cloudflare analytics row has a negative count.")
            }
            if (!DATE.matches(date)) {
                throw ApiFormatException("Cloudflare analytics row has a bad date.")
            }
            if (siteTag.isBlank()) {
                throw ApiFormatException("Cloudflare analytics row has no site tag.")
            }
            rows.add(DailyRow(siteTag, date, pageViews, visits))
        }
        return rows
    }

    /** Short human message for a REST error response. Never includes the token. */
    fun apiErrorMessage(body: String, httpCode: Int): String {
        val detail = try {
            val root = JSONObject(body)
            val errors = root.optJSONArray("errors")
            if (errors == null || errors.length() == 0) {
                null
            } else {
                val messages = ArrayList<String>()
                for (i in 0 until errors.length()) {
                    val message = errors.optJSONObject(i)?.optString("message", "").orEmpty().trim()
                    if (message.isNotEmpty()) messages.add(message)
                }
                messages.joinToString("; ").ifBlank { null }
            }
        } catch (e: JSONException) {
            null
        }
        val base = if (httpCode > 0) "Cloudflare API error (HTTP $httpCode)" else "Cloudflare API error"
        return if (detail == null) base else "$base: ${detail.take(140)}"
    }

    private fun parseObject(body: String): JSONObject = try {
        JSONObject(body)
    } catch (e: JSONException) {
        throw ApiFormatException("Cloudflare returned an unexpected response.")
    }

    private fun requireSuccess(root: JSONObject, body: String) {
        if (!root.optBoolean("success", false)) {
            throw ApiFormatException(apiErrorMessage(body, 0))
        }
    }
}
