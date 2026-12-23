package dev.parthsoni.cfwidget.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException

data class FetchResult(
    val accountId: String,
    val sites: List<Site>,
    val rows: List<DailyRow>,
    val fromDate: String,
    val toDate: String,
)

/**
 * Talks to the real Cloudflare API:
 *  1. GET  /accounts                              -> account id for this token
 *  2. GET  /accounts/{id}/rum/site_info/list      -> every Web Analytics site
 *  3. POST /graphql (rumPageloadEventsAdaptiveGroups) -> page views and visits per day
 *
 * The token is sent only in the Authorization header. It is never logged and
 * never put into an error message.
 */
class CloudflareClient(
    private val baseUrl: String = "https://api.cloudflare.com/client/v4",
    private val timeoutMs: Int = 8000,
) {
    suspend fun fetchAll(token: String, cachedAccountId: String?): FetchResult = withContext(Dispatchers.IO) {
        try {
            val accountId = cachedAccountId?.takeIf { it.isNotBlank() } ?: resolveAccount(token)
            val sites = fetchSites(token, accountId)
            val today = DateUtils.utcToday(System.currentTimeMillis())
            val from = DateUtils.addDays(today, -6)
            val rows = fetchRows(token, accountId, from, today)
            FetchResult(accountId, sites, rows, from, today)
        } catch (e: ApiFormatException) {
            throw CloudflareException(ErrorKind.API, e.message ?: "Cloudflare returned an unexpected response.")
        }
    }

    private fun resolveAccount(token: String): String {
        val accounts = CloudflareJson.parseAccounts(get(token, "$baseUrl/accounts?per_page=50"))
        return accounts.first()
    }

    private fun fetchSites(token: String, accountId: String): List<Site> {
        val all = ArrayList<Site>()
        var page = 1
        while (page <= 10) {
            val body = get(token, "$baseUrl/accounts/$accountId/rum/site_info/list?per_page=50&page=$page")
            val sites = CloudflareJson.parseSites(body)
            all.addAll(sites)
            if (sites.size < 50) break
            page++
        }
        return all.distinctBy { it.siteTag }
    }

    private fun fetchRows(token: String, accountId: String, from: String, to: String): List<DailyRow> {
        // Verified against the live Cloudflare GraphQL API with the attached token.
        val query = "query WidgetTraffic(\$accountTag: String!, \$from: Date!, \$to: Date!) {" +
            " viewer { accounts(filter: { accountTag: \$accountTag }) {" +
            " rumPageloadEventsAdaptiveGroups(limit: 1000," +
            " filter: { date_geq: \$from, date_leq: \$to }, orderBy: [date_ASC]) {" +
            " count sum { visits } dimensions { date siteTag }" +
            " } } } }"
        val payload = JSONObject()
            .put("query", query)
            .put(
                "variables",
                JSONObject()
                    .put("accountTag", accountId)
                    .put("from", from)
                    .put("to", to)
            )
            .toString()
        val body = post(token, "$baseUrl/graphql", payload)
        return CloudflareJson.parseRows(body)
    }

    private fun get(token: String, url: String): String = request(token, url, "GET", null)

    private fun post(token: String, url: String, payload: String): String =
        request(token, url, "POST", payload)

    private fun request(token: String, url: String, method: String, payload: String?): String {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "cloudflare-analytics-widget/1.0")
                if (payload != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
            }
            if (payload != null) {
                connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw CloudflareException(ErrorKind.API, CloudflareJson.apiErrorMessage(body, code))
            }
            if (body.isBlank()) {
                throw CloudflareException(ErrorKind.API, "Cloudflare returned an empty response.")
            }
            return body
        } catch (e: CloudflareException) {
            throw e
        } catch (e: ApiFormatException) {
            throw CloudflareException(ErrorKind.API, e.message ?: "Cloudflare returned an unexpected response.")
        } catch (e: SocketTimeoutException) {
            throw CloudflareException(ErrorKind.NETWORK, "Cloudflare did not answer in time.")
        } catch (e: UnknownHostException) {
            throw CloudflareException(ErrorKind.NETWORK, "No network connection.")
        } catch (e: SSLException) {
            throw CloudflareException(ErrorKind.NETWORK, "No secure network connection.")
        } catch (e: IOException) {
            throw CloudflareException(ErrorKind.NETWORK, "No network connection.")
        } finally {
            connection?.disconnect()
        }
    }
}
