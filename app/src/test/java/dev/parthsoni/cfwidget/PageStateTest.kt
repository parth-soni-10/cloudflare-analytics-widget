package dev.parthsoni.cfwidget

import dev.parthsoni.cfwidget.data.Site
import dev.parthsoni.cfwidget.data.WidgetNav
import dev.parthsoni.cfwidget.data.WidgetPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageStateTest {
    private val sites = (1..7).map { Site("tag-$it", "site-$it.pages.dev") }

    @Test
    fun startsOnToday() {
        val nav = WidgetNav()
        assertEquals(WidgetPage.TODAY, nav.page)
        assertEquals(0, nav.listPage)
    }

    @Test
    fun nextMovesForwardAndWraps() {
        var nav = WidgetNav()
        nav = nav.next()
        assertEquals(WidgetPage.WEEK, nav.page)
        nav = nav.next()
        assertEquals(WidgetPage.SITES, nav.page)
        nav = nav.next()
        assertEquals(WidgetPage.TODAY, nav.page)
    }

    @Test
    fun previousMovesBackAndWraps() {
        assertEquals(WidgetPage.SITES, WidgetNav().previous().page)
        assertEquals(WidgetPage.WEEK, WidgetNav(WidgetPage.SITES).previous().page)
        assertEquals(WidgetPage.TODAY, WidgetNav(WidgetPage.WEEK).previous().page)
    }

    @Test
    fun goToResetsListPage() {
        val nav = WidgetNav(WidgetPage.SITES, listPage = 3).goTo(WidgetPage.WEEK)
        assertEquals(WidgetPage.WEEK, nav.page)
        assertEquals(0, nav.listPage)
    }

    @Test
    fun fromIndexFallsBackToTodayForBadValues() {
        assertEquals(WidgetPage.TODAY, WidgetPage.fromIndex(-1))
        assertEquals(WidgetPage.TODAY, WidgetPage.fromIndex(99))
        assertEquals(WidgetPage.WEEK, WidgetPage.fromIndex(1))
        assertEquals(WidgetPage.SITES, WidgetPage.fromIndex(2))
    }

    @Test
    fun listPageCountMatchesRowsPerPage() {
        assertEquals(1, WidgetNav.listPageCount(0, 5))
        assertEquals(2, WidgetNav.listPageCount(7, 5))
        assertEquals(4, WidgetNav.listPageCount(7, 2))
        assertEquals(7, WidgetNav.listPageCount(7, 1))
        assertEquals(7, WidgetNav.listPageCount(7, 0))
    }

    @Test
    fun listNavigationClampsAtBothEnds() {
        var nav = WidgetNav(WidgetPage.SITES, listPage = 0)
        nav = nav.listPrevious(7, 5)
        assertEquals(0, nav.listPage)
        nav = nav.listNext(7, 5)
        assertEquals(1, nav.listPage)
        nav = nav.listNext(7, 5)
        assertEquals(1, nav.listPage)
    }

    @Test
    fun listNavigationIsIgnoredOnOtherPages() {
        val nav = WidgetNav(WidgetPage.WEEK, listPage = 0).listNext(7, 2)
        assertEquals(WidgetPage.WEEK, nav.page)
        assertEquals(0, nav.listPage)
    }

    @Test
    fun visibleSitesSlicesAndClamps() {
        assertEquals(listOf("tag-1"), WidgetNav(WidgetPage.SITES, 0).visibleSites(sites, 1).map { it.siteTag })
        assertEquals(
            listOf("tag-1", "tag-2", "tag-3", "tag-4", "tag-5"),
            WidgetNav(WidgetPage.SITES, 0).visibleSites(sites, 5).map { it.siteTag },
        )
        assertEquals(
            listOf("tag-6", "tag-7"),
            WidgetNav(WidgetPage.SITES, 1).visibleSites(sites, 5).map { it.siteTag },
        )
        // A saved page number beyond the end falls back to the last slice.
        assertEquals(
            listOf("tag-6", "tag-7"),
            WidgetNav(WidgetPage.SITES, 99).visibleSites(sites, 5).map { it.siteTag },
        )
        assertEquals(
            listOf("tag-7"),
            WidgetNav(WidgetPage.SITES, 99).visibleSites(sites, 1).map { it.siteTag },
        )
        assertTrue(WidgetNav(WidgetPage.SITES, 0).visibleSites(emptyList(), 5).isEmpty())
    }

    @Test
    fun clampedUpdatesListPageOnSitesPage() {
        val nav = WidgetNav(WidgetPage.SITES, 9).clamped(7, 2)
        assertEquals(3, nav.listPage)
    }
}
