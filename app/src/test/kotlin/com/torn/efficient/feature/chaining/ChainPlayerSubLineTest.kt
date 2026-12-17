package com.torn.efficient.feature.chaining

import com.torn.efficient.core.data.db.ChainOrigin
import com.torn.efficient.core.model.ChainPlayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * [chainPlayerSubLine] carries no FF text of its own anymore — the estimate
 * renders as the [com.torn.efficient.ui.components.FfBadge] box beside the
 * line (ADR-009), so the line must never contain an "FF" suffix.
 */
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

    @Test
    fun `sub line has no FF suffix`() {
        val line = chainPlayerSubLine(player(), nowMs = 0L)
        assertEquals("Okay · Faction #49319", line)
        assertFalse(line.contains("FF"))
    }

    @Test
    fun `unknown state leaves the faction segment only`() {
        val line = chainPlayerSubLine(player(state = null, factionId = null), nowMs = 0L)
        assertEquals("", line)
    }

    @Test
    fun `countdown follows the faction segment`() {
        val line = chainPlayerSubLine(player(until = 10L), nowMs = 0L)
        assertEquals("Okay · Faction #49319 · free in 10s", line)
    }
}
