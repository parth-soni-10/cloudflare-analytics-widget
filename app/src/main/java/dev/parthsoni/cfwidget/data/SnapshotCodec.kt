package dev.parthsoni.cfwidget.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Saves the last good Cloudflare snapshot in private app storage. It holds no token. */
object SnapshotCodec {
    fun encode(snapshot: Snapshot): String {
        val root = JSONObject()
        root.put("fromDate", snapshot.fromDate)
        root.put("toDate", snapshot.toDate)
        root.put("fetchedAtMillis", snapshot.fetchedAtMillis)
        val sites = JSONArray()
        for (site in snapshot.sites) {
            sites.put(JSONObject().put("siteTag", site.siteTag).put("host", site.host))
        }
        root.put("sites", sites)
        val rows = JSONArray()
        for (row in snapshot.rows) {
            rows.put(
                JSONObject()
                    .put("siteTag", row.siteTag)
                    .put("date", row.date)
                    .put("pageViews", row.pageViews)
                    .put("visits", row.visits)
            )
        }
        root.put("rows", rows)
        return root.toString()
    }

    /** Returns null when the saved text is missing or malformed; the caller then shows an error. */
    fun decode(raw: String?): Snapshot? {
        if (raw.isNullOrBlank()) return null
        return try {
            val root = JSONObject(raw)
            val fromDate = root.getString("fromDate")
            val toDate = root.getString("toDate")
            val fetchedAt = root.getLong("fetchedAtMillis")
            if (DateUtils.parse(fromDate) == null || DateUtils.parse(toDate) == null || fetchedAt <= 0L) {
                return null
            }
            val sitesArray = root.getJSONArray("sites")
            val sites = ArrayList<Site>()
            for (i in 0 until sitesArray.length()) {
                val site = sitesArray.getJSONObject(i)
                sites.add(Site(site.getString("siteTag"), site.getString("host")))
            }
            val rowsArray = root.getJSONArray("rows")
            val rows = ArrayList<DailyRow>()
            for (i in 0 until rowsArray.length()) {
                val row = rowsArray.getJSONObject(i)
                val pageViews = row.getLong("pageViews")
                val visits = row.getLong("visits")
                if (pageViews < 0L || visits < 0L) return null
                rows.add(DailyRow(row.getString("siteTag"), row.getString("date"), pageViews, visits))
            }
            Snapshot(sites, rows, fromDate, toDate, fetchedAt)
        } catch (e: JSONException) {
            null
        }
    }
}
