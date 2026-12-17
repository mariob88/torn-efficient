package com.torn.efficient.core.timer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure deadline math behind the double-tap timers. The scheduling side
 * (clock-app intent, AlarmManager, notifications) needs a device; this covers
 * the part the UI and the receiver share, so a wrong fill time can never reach
 * the user.
 */
class TimerServiceTest {

    private val lastUpdatedMs = 1_700_000_000_000L // 2023-11-14T22:13:20Z

    // --- fillAt -------------------------------------------------------------

    @Test
    fun `fillAt adds the missing points to the snapshot time`() {
        // 95/100 energy, 300s per point -> fills 5 * 300 = 1500s after the snapshot.
        val fillAt = TimerService.fillAt(lastUpdatedMs, 95, 100, 300)
        assertEquals(lastUpdatedMs / 1000L + 1500, fillAt)
    }

    @Test
    fun `fillAt is null when the bar is already full`() {
        assertNull(TimerService.fillAt(lastUpdatedMs, 100, 100, 300))
    }

    @Test
    fun `fillAt is null for degenerate parameters`() {
        assertNull(TimerService.fillAt(lastUpdatedMs, 50, 0, 300))   // max <= 0
        assertNull(TimerService.fillAt(lastUpdatedMs, 50, -1, 300))  // max < 0
        assertNull(TimerService.fillAt(lastUpdatedMs, 50, 100, 0))   // secondsPerPoint <= 0
        assertNull(TimerService.fillAt(lastUpdatedMs, 50, 100, -5))
    }

    // --- projected ----------------------------------------------------------

    @Test
    fun `projected gains one point per interval`() {
        assertEquals(95, TimerService.projected(95, 100, 300, 299))  // not yet a full point
        assertEquals(96, TimerService.projected(95, 100, 300, 300))
        assertEquals(97, TimerService.projected(95, 100, 300, 800))
        assertEquals(98, TimerService.projected(95, 100, 300, 900))
    }

    @Test
    fun `projected clamps at max`() {
        assertEquals(100, TimerService.projected(95, 100, 300, 10_000))
    }

    @Test
    fun `projected returns the input unchanged when full or degenerate`() {
        assertEquals(100, TimerService.projected(100, 100, 300, 1000))
        assertEquals(50, TimerService.projected(50, 0, 300, 1000))
        assertEquals(50, TimerService.projected(50, 100, 0, 1000))
    }

    // --- chunked regen (energy) ------------------------------------------------

    @Test
    fun `projectedChunks gains a whole chunk per interval, never point by point`() {
        // Issue #92 review: energy arrives +5 at once every chunkSeconds.
        assertEquals(90, TimerService.projectedChunks(90, 100, 5, 600, 599))   // not yet a chunk
        assertEquals(95, TimerService.projectedChunks(90, 100, 5, 600, 600))  // first chunk lands
        assertEquals(100, TimerService.projectedChunks(90, 100, 5, 600, 1200)) // clamped at max
        assertEquals(90, TimerService.projectedChunks(90, 100, 5, 600, 0))
    }

    @Test
    fun `projectedChunks returns the input unchanged when full or degenerate`() {
        assertEquals(100, TimerService.projectedChunks(100, 100, 5, 600, 1000))
        assertEquals(50, TimerService.projectedChunks(50, 0, 5, 600, 1000))
        assertEquals(50, TimerService.projectedChunks(50, 100, 0, 600, 1000))
        assertEquals(50, TimerService.projectedChunks(50, 100, 5, 0, 1000))
    }

    @Test
    fun `fillAtChunks fills in whole chunks`() {
        // 90/100, chunks of 5 every 600s -> one chunk (missing 10 = 2 chunks).
        assertEquals(lastUpdatedMs / 1000L + 1200, TimerService.fillAtChunks(lastUpdatedMs, 90, 100, 5, 600))
        // Missing not a multiple of the chunk still rounds up to whole chunks.
        assertEquals(lastUpdatedMs / 1000L + 600, TimerService.fillAtChunks(lastUpdatedMs, 98, 100, 5, 600))
        assertNull(TimerService.fillAtChunks(lastUpdatedMs, 100, 100, 5, 600))
        assertNull(TimerService.fillAtChunks(lastUpdatedMs, 50, 0, 5, 600))
        assertNull(TimerService.fillAtChunks(lastUpdatedMs, 50, 100, 0, 600))
        assertNull(TimerService.fillAtChunks(lastUpdatedMs, 50, 100, 5, 0))
    }

    // --- timerLengthSeconds -------------------------------------------------

    @Test
    fun `timerLengthSeconds truncates to whole seconds`() {
        assertEquals(90, TimerService.timerLengthSeconds(90_999, 0))
        assertEquals(1, TimerService.timerLengthSeconds(1_999, 0))
    }

    @Test
    fun `timerLengthSeconds is zero for past or equal deadlines`() {
        assertEquals(0, TimerService.timerLengthSeconds(0, 0))
        assertEquals(0, TimerService.timerLengthSeconds(500, 1_000))
    }

    @Test
    fun `timerLengthSeconds clamps to Int max`() {
        assertEquals(Int.MAX_VALUE, TimerService.timerLengthSeconds(Long.MAX_VALUE, 0))
    }

    // --- notificationId -----------------------------------------------------

    @Test
    fun `notificationId is stable for the same label`() {
        assertEquals(TimerService.notificationId("Energy"), TimerService.notificationId("Energy"))
    }

    @Test
    fun `notificationId stays in the timer range`() {
        // Above the automatic alerts (1001/1002 status, 2001 travel) so a
        // user timer and a transition alert never share a slot.
        val id = TimerService.notificationId("Landing at Torn")
        assertTrue(id >= 3000)
        assertTrue(id < 3000 + 0x10000)
    }
}
