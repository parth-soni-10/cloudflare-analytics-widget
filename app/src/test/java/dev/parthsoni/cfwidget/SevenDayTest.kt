package dev.parthsoni.cfwidget

import dev.parthsoni.cfwidget.data.DailyRow
import dev.parthsoni.cfwidget.data.SevenDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SevenDayTest {

    @Test
    fun buildsSevenUtcDaysEndingOnAnchor() {
        val rows = listOf(
            // Same site tag and date on two hostnames: both rows must be summed.
            DailyRow("tag-a", "2026-12-23", pageViews = 5, visits = 3),
            DailyRow("tag-a", "2026-12-23", pageViews = 7, visits = 4),
            DailyRow("tag-a", "2026-12-17", pageViews = 2, visits = 1),
            // Other site and out-of-window rows must be ignored.
            DailyRow("tag-b", "2026-12-23", pageViews = 900, visits = 500),
            DailyRow("tag-a", "2026-12-16", pageViews = 100, visits = 50),
        )
        val series = SevenDay.forSite(rows, "tag-a", "2026-12-23")

        assertEquals(7, series.days.size)
        assertEquals("2026-12-17", series.days.first().date)
        assertEquals("2026-12-23", series.days.last().date)
        assertEquals(listOf("Thu", "Fri", "Sat", "Sun", "Mon", "Tue", "Wed"), series.days.map { it.label })

        val today = series.days.last()
        assertEquals(12L, today.pageViews)
        assertEquals(7L, today.visits)
        assertEquals(2L, series.days.first().pageViews)
        assertEquals(1L, series.days.first().visits)

        // Days with no row are real zeros, not missing.
        assertEquals(0L, series.days[1].pageViews)
        assertEquals(0L, series.days[1].visits)

        assertEquals(14L, series.totalPageViews)
        assertEquals(8L, series.totalVisits)
        assertEquals(12L, series.maxValue)
    }

    @Test
    fun emptyRowsGiveAllZeroSeries() {
        val series = SevenDay.forSite(emptyList(), "tag-a", "2026-12-23")
        assertEquals(7, series.days.size)
        assertEquals(0L, series.totalPageViews)
        assertEquals(0L, series.totalVisits)
        assertEquals(0L, series.maxValue)
        assertEquals(0L, series.on("2026-12-23")!!.pageViews)
        assertNull(series.on("2026-12-24"))
    }

    @Test
    fun unknownSiteTagGetsZeros() {
        val rows = listOf(DailyRow("tag-b", "2026-12-23", pageViews = 42, visits = 20))
        val series = SevenDay.forSite(rows, "tag-a", "2026-12-23")
        assertEquals(0L, series.totalPageViews)
        assertEquals(0L, series.totalVisits)
    }

    @Test
    fun windowCrossesYearBoundary() {
        val rows = listOf(
            DailyRow("tag-a", "2026-12-27", pageViews = 1, visits = 1),
            DailyRow("tag-a", "2027-01-02", pageViews = 9, visits = 4),
        )
        val series = SevenDay.forSite(rows, "tag-a", "2027-01-02")
        assertEquals("2026-12-27", series.days.first().date)
        assertEquals("2027-01-02", series.days.last().date)
        assertEquals("Sun", series.days.first().label)
        assertEquals("Sat", series.days.last().label)
        assertEquals(10L, series.totalPageViews)
        assertEquals(5L, series.totalVisits)
    }

    @Test
    fun maxValueUsesTheLargerOfTheTwoSeries() {
        val rows = listOf(DailyRow("tag-a", "2026-12-22", pageViews = 3, visits = 8))
        val series = SevenDay.forSite(rows, "tag-a", "2026-12-23")
        assertEquals(8L, series.maxValue)
    }
}
