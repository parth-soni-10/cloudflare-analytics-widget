package dev.parthsoni.cfwidget.data

/** The three card pages, in the order the chevrons move through them. */
enum class WidgetPage(val index: Int) {
    TODAY(0),
    WEEK(1),
    SITES(2);

    companion object {
        const val COUNT = 3

        fun fromIndex(index: Int): WidgetPage = entries.firstOrNull { it.index == index } ?: TODAY
    }
}

/**
 * Pure page state for one card: which of the three pages is showing and which
 * slice of the site list is visible on page 3. A home-screen widget cannot get
 * finger-drag events, so every change here comes from a tap on a chevron or
 * a dot.
 */
data class WidgetNav(
    val page: WidgetPage = WidgetPage.TODAY,
    val listPage: Int = 0,
) {
    fun goTo(target: WidgetPage): WidgetNav = WidgetNav(target, 0)

    fun next(): WidgetNav = goTo(WidgetPage.fromIndex((page.index + 1) % WidgetPage.COUNT))

    fun previous(): WidgetNav =
        goTo(WidgetPage.fromIndex((page.index + WidgetPage.COUNT - 1) % WidgetPage.COUNT))

    fun withListPage(target: Int, siteCount: Int, rowsPerPage: Int): WidgetNav {
        if (page != WidgetPage.SITES) return this
        val pages = listPageCount(siteCount, rowsPerPage)
        return copy(listPage = target.coerceIn(0, pages - 1))
    }

    fun listNext(siteCount: Int, rowsPerPage: Int): WidgetNav =
        withListPage(listPage + 1, siteCount, rowsPerPage)

    fun listPrevious(siteCount: Int, rowsPerPage: Int): WidgetNav =
        withListPage(listPage - 1, siteCount, rowsPerPage)

    fun clamped(siteCount: Int, rowsPerPage: Int): WidgetNav =
        withListPage(listPage, siteCount, rowsPerPage)

    fun visibleSites(sites: List<Site>, rowsPerPage: Int): List<Site> {
        val per = rowsPerPage.coerceAtLeast(1)
        val pages = listPageCount(sites.size, per)
        val safePage = listPage.coerceIn(0, pages - 1)
        return sites.drop(safePage * per).take(per)
    }

    companion object {
        const val ROWS_COMPACT = 1
        const val ROWS_MEDIUM = 2
        const val ROWS_LARGE = 6

        fun listPageCount(siteCount: Int, rowsPerPage: Int): Int {
            val per = rowsPerPage.coerceAtLeast(1)
            return if (siteCount <= 0) 1 else (siteCount + per - 1) / per
        }
    }
}
