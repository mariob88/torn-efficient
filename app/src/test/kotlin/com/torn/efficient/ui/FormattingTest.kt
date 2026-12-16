package com.torn.efficient.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class FormattingTest {

    @Test
    fun `countdown formats hours and minutes`() {
        val now = 1000L
        assertEquals("1h 1m", Formatting.countdownFrom(3661L, now)) // 1h1m from now
    }

    @Test
    fun `countdown formats minutes and seconds`() {
        val now = 0L
        assertEquals("2m 5s", Formatting.countdownFrom(125L, now))
    }

    @Test
    fun `countdown formats seconds`() {
        val now = 0L
        assertEquals("45s", Formatting.countdownFrom(45L, now))
    }

    @Test
    fun `countdown returns null when past or absent`() {
        assertNull(Formatting.countdownFrom(10L, 20_000L)) // target already past
        assertNull(Formatting.countdownFrom(null, 20_000L))
    }

    @Test
    fun `countdown includes days for long timers`() {
        val days = 13L * 86_400 + 5 * 3_600
        assertEquals("13d 5h", Formatting.duration(days))
        assertEquals("13d 5h", Formatting.countdownFrom(days, 0L))
    }

    @Test
    fun `duration formats short spans`() {
        assertEquals("3h 32m", Formatting.duration(3 * 3_600 + 32 * 60))
        assertEquals("2m 5s", Formatting.duration(125))
        assertEquals("45s", Formatting.duration(45))
        assertEquals("0s", Formatting.duration(-10))
    }

    @Test
    fun `relative time ago`() {
        val now = 2_000_000L // 2000 seconds of device time
        assertEquals("5m ago", Formatting.relative(1700L, now))
        assertEquals("1h ago", Formatting.relative(2000L - 3600, now))
        assertEquals("2d ago", Formatting.relative(2000L - 86400 * 2, now))
    }

    @Test
    fun `money and number formatting are stable`() {
        assertEquals("1,234 TC", Formatting.money(1234))
        assertEquals("1,234", Formatting.number(1234))
    }

    @Test
    fun `percent clamps and guards zero`() {
        assertEquals(50, Formatting.percent(5, 10))
        assertEquals(0, Formatting.percent(5, 0))
        assertEquals(100, Formatting.percent(10, 10))
    }

    @Test
    fun `abbreviateStats compacts battle-stat counts`() {
        assertEquals("0", Formatting.abbreviateStats(0))
        assertEquals("999", Formatting.abbreviateStats(999))
        assertEquals("1k", Formatting.abbreviateStats(1_000))
        assertEquals("12.3k", Formatting.abbreviateStats(12_345))
        assertEquals("237k", Formatting.abbreviateStats(237_000))
        assertEquals("1.4M", Formatting.abbreviateStats(1_400_000))
        assertEquals("568M", Formatting.abbreviateStats(568_000_000))
        assertEquals("2.3B", Formatting.abbreviateStats(2_300_000_000))
        assertEquals("1T", Formatting.abbreviateStats(1_000_000_000_000L))
    }

    @Test
    fun `abbreviateStats promotes values that would round to 1000`() {
        assertEquals("1M", Formatting.abbreviateStats(999_600))
        assertEquals("999k", Formatting.abbreviateStats(999_400))
    }

    @Test
    fun `dateTime names the day relative to now`() {
        val now = local(2026, Calendar.DECEMBER, 2, 12, 0) * 1000L
        assertEquals("Today 03:44", Formatting.dateTime(local(2026, Calendar.DECEMBER, 2, 3, 44), now))
        assertEquals("Tomorrow 03:44", Formatting.dateTime(local(2026, Calendar.DECEMBER, 3, 3, 44), now))
        assertEquals("Yesterday 23:10", Formatting.dateTime(local(2026, Calendar.DECEMBER, 1, 23, 10), now))
    }

    @Test
    fun `dateTime shows a date for other days and adds the year when it differs`() {
        val now = local(2026, Calendar.DECEMBER, 2, 12, 0) * 1000L
        val sameYear = local(2026, Calendar.DECEMBER, 20, 9, 5)
        val nextYear = local(2027, Calendar.JANUARY, 4, 9, 5)

        assertEquals(format("d MMM HH:mm", sameYear), Formatting.dateTime(sameYear, now))
        assertEquals(format("d MMM yyyy HH:mm", nextYear), Formatting.dateTime(nextYear, now))
    }

    @Test
    fun `dayStart is local midnight`() {
        val ts = local(2026, Calendar.DECEMBER, 2, 3, 44)
        assertEquals(local(2026, Calendar.DECEMBER, 2, 0, 0), Formatting.dayStart(ts))
    }

    @Test
    fun `dayLabel names today, yesterday and dates`() {
        val now = local(2026, Calendar.DECEMBER, 2, 12, 0) * 1000L
        assertEquals("Today", Formatting.dayLabel(local(2026, Calendar.DECEMBER, 2, 9, 0), now))
        assertEquals("Yesterday", Formatting.dayLabel(local(2026, Calendar.DECEMBER, 1, 9, 0), now))
        assertEquals(
            format("EEEE, d MMM", local(2026, Calendar.DECEMBER, 20, 9, 0)),
            Formatting.dayLabel(local(2026, Calendar.DECEMBER, 20, 9, 0), now),
        )
        assertEquals(
            format("d MMM yyyy", local(2027, Calendar.JANUARY, 4, 9, 0)),
            Formatting.dayLabel(local(2027, Calendar.JANUARY, 4, 9, 0), now),
        )
    }

    /** Epoch seconds for a wall-clock time in the device's default zone. */
    private fun local(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month, day, hour, minute, 0)
        }.timeInMillis / 1000L

    private fun format(pattern: String, epochSeconds: Long): String =
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(epochSeconds * 1000L))
}