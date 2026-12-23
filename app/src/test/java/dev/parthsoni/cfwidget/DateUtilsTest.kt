package dev.parthsoni.cfwidget

import dev.parthsoni.cfwidget.data.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class DateUtilsTest {

    @Test
    fun utcTodayUsesUtcNotLocalTime() {
        assertEquals("1970-01-01", DateUtils.utcToday(0L))
        assertEquals("2026-12-23", DateUtils.utcToday(Instant.parse("2026-12-23T23:59:59Z").toEpochMilli()))
        assertEquals("2026-12-24", DateUtils.utcToday(Instant.parse("2026-12-24T00:00:01Z").toEpochMilli()))
    }

    @Test
    fun sevenDayWindowIsOldestFirstAndSevenLong() {
        assertEquals(
            listOf("2026-12-17", "2026-12-18", "2026-12-19", "2026-12-20", "2026-12-21", "2026-12-22", "2026-12-23"),
            DateUtils.sevenDayWindow("2026-12-23"),
        )
        assertEquals(7, DateUtils.sevenDayWindow("2026-01-03").size)
        assertEquals("2025-12-28", DateUtils.sevenDayWindow("2026-01-03").first())
    }

    @Test
    fun addDaysHandlesMonthAndYearEdges() {
        assertEquals("2027-01-02", DateUtils.addDays("2026-12-30", 3))
        assertEquals("2026-02-28", DateUtils.addDays("2026-03-01", -1))
        assertEquals("2025-12-31", DateUtils.addDays("2026-01-01", -1))
    }

    @Test
    fun parseRejectsImpossibleAndMalformedDates() {
        assertNull(DateUtils.parse("2026-02-30"))
        assertNull(DateUtils.parse("2026-2-3"))
        assertNull(DateUtils.parse("23-12-2026"))
        assertNull(DateUtils.parse(""))
        assertEquals("2024-02-29", DateUtils.iso(DateUtils.require("2024-02-29")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun sevenDayWindowRejectsBadAnchor() {
        DateUtils.sevenDayWindow("not-a-date")
    }

    @Test
    fun dayLabelsAndFormatting() {
        assertEquals("Wed", DateUtils.dayShort("2026-12-23"))
        assertEquals("23 Dec", DateUtils.dayMonth("2026-12-23"))
        val millis = Instant.parse("2026-12-23T20:05:00Z").toEpochMilli()
        assertEquals("23 Dec 2026, 20:05", DateUtils.formatLocal(millis, ZoneOffset.UTC))
        assertEquals("20:05", DateUtils.formatClockLocal(millis, ZoneOffset.UTC))
    }
}
