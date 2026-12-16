package com.torn.efficient.feature.chaining

import com.torn.efficient.core.data.db.ChainOrigin
import com.torn.efficient.core.model.ChainPlayer
import com.torn.efficient.core.model.EstimateSource
import com.torn.efficient.core.model.PlayerEstimate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** The FF suffix in [chainPlayerSubLine] is opt-in data and must never leak when absent. */
class ChainPlayerSubLineTest {

    private fun player(
        playerId: Int? = 1,
        state: String? = "Okay",
        factionId: Int? = 49319,
        until: Long? = null,
    ) = ChainPlayer(
        targetId = 1,
        playerId = playerId,
        name = "Target",
        level = 5,
        factionId = factionId,
        state = state,
        until = until,
        lastActionStatus = null,
        lastActionAt = null,
        origin = ChainOrigin.MANUAL,
        originRef = null,
        position = 0,
    )

    private fun estimate(fairFight: Double?) = PlayerEstimate(
        playerId = 1,
        fairFight = fairFight,
        bsEstimate = null,
        bsEstimateHuman = null,
        source = EstimateSource.BSS,
        updatedAt = null,
        distributionHuman = null,
    )

    @Test
    fun `sub line has no FF suffix without an estimate`() {
        val line = chainPlayerSubLine(player(), ffEstimate = null, nowMs = 0L)
        assertEquals("Okay · Faction #49319", line)
        assertFalse(line.contains("FF"))
    }

    @Test
    fun `sub line appends the estimate when present`() {
        val line = chainPlayerSubLine(player(), ffEstimate = estimate(1.42), nowMs = 0L)
        assertEquals("Okay · Faction #49319 · FF 1.42", line)
    }

    @Test
    fun `blank estimate renders no suffix`() {
        val line = chainPlayerSubLine(player(), ffEstimate = estimate(null), nowMs = 0L)
        assertFalse(line.contains("FF"))
        assertEquals("Okay · Faction #49319", line)
    }

    @Test
    fun `unknown state still shows the estimate last`() {
        val line = chainPlayerSubLine(player(state = null, factionId = null), ffEstimate = estimate(2.0), nowMs = 0L)
        assertEquals("FF 2.00", line)
    }

    @Test
    fun `estimate follows the free-in countdown`() {
        val line = chainPlayerSubLine(player(until = 10L), ffEstimate = estimate(3.5), nowMs = 0L)
        assertEquals("Okay · Faction #49319 · free in 10s · FF 3.50", line)
    }
}