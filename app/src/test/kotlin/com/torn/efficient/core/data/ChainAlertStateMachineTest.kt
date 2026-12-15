package com.torn.efficient.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure tests for the chain watcher's alert state machine (plan §5.5):
 * threshold firing, alarm arming, lag classification and the
 * two-reading ENDED rule. No Android, no clocks, no network.
 */
class ChainAlertStateMachineTest {

    private fun reading(
        chainId: Long = 0,
        current: Int = 0,
        max: Int = 0,
        timeout: Int = 0,
        cooldown: Long = 0,
    ) = ChainAlertStateMachine.Reading(
        chainId = chainId,
        current = current,
        max = max,
        timeout = timeout,
        cooldown = cooldown,
    )

    private fun onReading(
        memory: ChainAlertStateMachine.Memory,
        reading: ChainAlertStateMachine.Reading,
        nowSeconds: Long = 1_000,
        nowElapsed: Long = 0,
    ) = ChainAlertStateMachine.onReading(memory, reading, nowSeconds, nowElapsed)

    // --- phase classification -------------------------------------------------

    @Test
    fun `phase classifies running lagging cooldown and no-chain`() {
        val now = 1_000L
        assertEquals(
            ChainAlertStateMachine.ChainPhase.RUNNING,
            ChainAlertStateMachine.phaseOf(reading(current = 5, timeout = 120), now),
        )
        // timeout == 0 with a live chain = replica lag.
        assertEquals(
            ChainAlertStateMachine.ChainPhase.LAGGING,
            ChainAlertStateMachine.phaseOf(reading(current = 5, timeout = 0), now),
        )
        assertEquals(
            ChainAlertStateMachine.ChainPhase.ON_COOLDOWN,
            ChainAlertStateMachine.phaseOf(reading(current = 0, cooldown = now + 60), now),
        )
        assertEquals(
            ChainAlertStateMachine.ChainPhase.NO_CHAIN,
            ChainAlertStateMachine.phaseOf(reading(current = 0, cooldown = 0), now),
        )
    }

    // --- RUNNING: threshold firing ----------------------------------------------

    @Test
    fun `running reading fires every unfired threshold whose time has arrived`() {
        // timeout = 25 → all three countdown thresholds have arrived.
        val decision = onReading(ChainAlertStateMachine.Memory(), reading(chainId = 7, current = 5, max = 10, timeout = 25))
        assertEquals(
            setOf(ChainThreshold.T90, ChainThreshold.T60, ChainThreshold.T30),
            decision.fired,
        )
        assertFalse(decision.chainEnded)
        // All fired → no future alarm to arm.
        assertNull(decision.nextAlarmAtElapsed)
    }

    @Test
    fun `thresholds never re-fire for the same chain`() {
        var memory = ChainAlertStateMachine.Memory()
        val first = onReading(memory, reading(chainId = 7, current = 5, max = 10, timeout = 25))
        assertEquals(3, first.fired.size)
        memory = first.memory
        // Same chain, still running: nothing fires again.
        val second = onReading(memory, reading(chainId = 7, current = 4, max = 10, timeout = 20))
        assertTrue(second.fired.isEmpty())
        assertEquals(first.memory.firedMask, second.memory.firedMask)
    }

    @Test
    fun `running reading arms the next unfired threshold alarm`() {
        // timeout = 95 → T90 is 5s in the future; T60/T30 further out.
        val decision = onReading(
            ChainAlertStateMachine.Memory(),
            reading(chainId = 7, current = 5, max = 10, timeout = 95),
            nowElapsed = 50_000,
        )
        assertTrue(decision.fired.isEmpty())
        assertEquals(55_000L, decision.nextAlarmAtElapsed) // 50_000 + (95 - 90) * 1000
    }

    @Test
    fun `a brand-new chain id resets the fired mask`() {
        var memory = onReading(ChainAlertStateMachine.Memory(), reading(chainId = 1, current = 9, max = 10, timeout = 25)).memory
        // Different chain → thresholds fire again from scratch.
        val decision = onReading(memory, reading(chainId = 2, current = 9, max = 10, timeout = 25))
        assertEquals(
            setOf(ChainThreshold.T90, ChainThreshold.T60, ChainThreshold.T30),
            decision.fired,
        )
    }

    // --- LAGGING ----------------------------------------------------------------

    @Test
    fun `lagging reading produces no alerts and no alarm`() {
        val decision = onReading(ChainAlertStateMachine.Memory(), reading(chainId = 7, current = 5, timeout = 0))
        assertEquals(ChainAlertStateMachine.ChainPhase.LAGGING, decision.phase)
        assertTrue(decision.fired.isEmpty())
        assertNull(decision.nextAlarmAtElapsed)
        assertFalse(decision.chainEnded)
    }

    @Test
    fun `lagging keeps the fired mask so a later running reading does not re-fire`() {
        var memory = onReading(ChainAlertStateMachine.Memory(), reading(chainId = 7, current = 5, max = 10, timeout = 25)).memory
        // Replica lag hides the timeout: no re-fire bookkeeping loss.
        val lagging = onReading(memory, reading(chainId = 7, current = 5, timeout = 0))
        assertEquals(memory.firedMask, lagging.memory.firedMask)
        // Chain still running afterwards: thresholds stay fired.
        val running = onReading(lagging.memory, reading(chainId = 7, current = 4, max = 10, timeout = 20))
        assertTrue(running.fired.isEmpty())
    }

    // --- ENDED detection -----------------------------------------------------------

    @Test
    fun `ended needs two consecutive gone readings`() {
        var memory = ChainAlertStateMachine.Memory()
        // Live chain: no end.
        memory = onReading(memory, reading(chainId = 7, current = 5, max = 10, timeout = 120)).memory
        // First gone reading (idle placeholder id = 0): remembered, not fired.
        val firstGone = onReading(memory, reading(chainId = 0, current = 0, timeout = 0))
        assertTrue(firstGone.fired.isEmpty())
        assertFalse(firstGone.chainEnded)
        assertEquals(7, firstGone.memory.lastEndedChainId)
        memory = firstGone.memory
        // Second consecutive gone reading: ENDED fires, chain was dropped (never hit max).
        val secondGone = onReading(memory, reading(chainId = 0, current = 0, timeout = 0))
        assertTrue(secondGone.chainEnded)
        assertFalse(secondGone.chainCompleted)
        assertTrue(ChainThreshold.ENDED in secondGone.fired)
    }

    @Test
    fun `ended splits completed from dropped via peak tracking`() {
        var memory = ChainAlertStateMachine.Memory()
        // Chain reaches its max → peak reached → completed when it ends.
        memory = onReading(memory, reading(chainId = 7, current = 10, max = 10, timeout = 120)).memory
        // First gone reading (idle placeholder id = 0): remembered, not fired.
        memory = onReading(memory, reading(chainId = 0, current = 0, timeout = 0)).memory
        // Second consecutive gone reading: ENDED fires, chain was completed (peak reached max).
        val ended = onReading(memory, reading(chainId = 0, current = 0, timeout = 0))
        assertTrue(ended.chainEnded)
        assertTrue(ended.chainCompleted)
    }

    @Test
    fun `the idle placeholder does not count as a new chain for the fired mask`() {
        var memory = onReading(ChainAlertStateMachine.Memory(), reading(chainId = 5, current = 9, max = 10, timeout = 25)).memory
        val maskAfterChain = memory.firedMask
        // Live idle payload (id = 0, current = 0): must NOT reset the fired mask,
        // otherwise ENDED bookkeeping loses its past.
        val gone = onReading(memory, reading(chainId = 0, current = 0, timeout = 0))
        assertEquals(maskAfterChain, gone.memory.firedMask)
    }

    @Test
    fun `a new running chain after an end resets thresholds and peak`() {
        var memory = ChainAlertStateMachine.Memory()
        memory = onReading(memory, reading(chainId = 7, current = 10, max = 10, timeout = 120)).memory
        memory = onReading(memory, reading(chainId = 0, current = 0, timeout = 0)).memory
        memory = onReading(memory, reading(chainId = 0, current = 0, timeout = 0)).memory // ENDED fires
        // A fresh chain starts: thresholds fire again, peak resets.
        val fresh = onReading(memory, reading(chainId = 8, current = 1, max = 10, timeout = 95))
        assertTrue(fresh.fired.isEmpty()) // timeout 95 → nothing arrived yet
        assertEquals(5_000L, fresh.nextAlarmAtElapsed) // nowElapsed = 0 → alarm at 5s
        assertFalse(fresh.memory.peakReached)
    }
}
