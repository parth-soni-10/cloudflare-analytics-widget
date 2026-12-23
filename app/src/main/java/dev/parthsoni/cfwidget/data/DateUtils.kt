package dev.parthsoni.cfwidget.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.TextStyle
import java.util.Locale

/**
 * All Cloudflare Web Analytics days are UTC days. The card keeps every date as
 * an ISO yyyy-MM-dd string in UTC, and only converts to local time for the
 * "updated" clock time.
 */
object DateUtils {
    private val ISO = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val ISO_FORMAT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val DAY_MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.US)
    private val DATE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.US)
    private val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    fun iso(date: LocalDate): String = date.format(ISO_FORMAT)

    /** Strict parse: rejects bad shapes and impossible dates such as 2026-02-30. */
    fun parse(value: String): LocalDate? {
        if (!ISO.matches(value)) return null
        return try {
            LocalDate.parse(value, ISO_FORMAT)
        } catch (e: DateTimeParseException) {
            null
        }
    }

    fun require(value: String): LocalDate =
        parse(value) ?: throw IllegalArgumentException("Not an ISO date: $value")

    fun utcToday(nowMillis: Long): String =
        iso(Instant.ofEpochMilli(nowMillis).atZone(ZoneOffset.UTC).toLocalDate())

    fun addDays(value: String, days: Int): String =
        iso(require(value).plusDays(days.toLong()))

    /** Seven UTC days ending on [today], oldest first. */
    fun sevenDayWindow(today: String): List<String> {
        val date = require(today)
        return (6 downTo 0).map { iso(date.minusDays(it.toLong())) }
    }

    fun dayShort(value: String): String =
        require(value).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US)

    fun dayMonth(value: String): String = require(value).format(DAY_MONTH)

    fun formatLocal(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zone).format(DATE_TIME)

    fun formatClockLocal(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zone).format(CLOCK)
}
