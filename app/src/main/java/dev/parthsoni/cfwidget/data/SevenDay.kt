package dev.parthsoni.cfwidget.data

/**
 * Builds the seven-day series for one site tag. The window is anchored to the
 * day the data was fetched in UTC, not to "now", so saved data is never drawn
 * with days it does not cover. A day with no Cloudflare row is a real zero:
 * no page loads were recorded for that site that day.
 */
object SevenDay {
    data class Day(
        val date: String,
        val label: String,
        val pageViews: Long,
        val visits: Long,
    )

    data class Series(val days: List<Day>) {
        val totalPageViews: Long get() = days.sumOf { it.pageViews }
        val totalVisits: Long get() = days.sumOf { it.visits }
        val maxValue: Long get() = days.maxOfOrNull { maxOf(it.pageViews, it.visits) } ?: 0L
        fun on(date: String): Day? = days.firstOrNull { it.date == date }
    }

    fun forSite(rows: List<DailyRow>, siteTag: String, anchorDate: String): Series {
        val window = DateUtils.sevenDayWindow(anchorDate)
        val views = HashMap<String, Long>()
        val visits = HashMap<String, Long>()
        for (row in rows) {
            if (row.siteTag != siteTag || row.date !in window) continue
            views[row.date] = (views[row.date] ?: 0L) + row.pageViews
            visits[row.date] = (visits[row.date] ?: 0L) + row.visits
        }
        return Series(
            window.map { date ->
                Day(
                    date = date,
                    label = DateUtils.dayShort(date),
                    pageViews = views[date] ?: 0L,
                    visits = visits[date] ?: 0L,
                )
            }
        )
    }
}
