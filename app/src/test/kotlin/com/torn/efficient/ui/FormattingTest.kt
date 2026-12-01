package com.torn.efficient.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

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
}