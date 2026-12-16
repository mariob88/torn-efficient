package com.torn.efficient.feature.status

import com.torn.efficient.core.model.EstimateSource
import com.torn.efficient.core.model.PlayerEstimate
import com.torn.efficient.core.model.WarMember
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The FF suffix in [memberSecondLine] is opt-in data and must never leak when absent. */
class MemberSecondLineTest {

    private fun member(
        id: Long = 1,
        name: String = "Member",
        level: Int = 5,
        position: String? = "Member",
        state: String = "Okay",
    ) = WarMember(id = id, name = name, level = level, position = position, statusState = state)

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
    fun `second line has no FF suffix without an estimate`() {
        val line = memberSecondLine(member(), showLevel = false, ffEstimate = null, nowMs = 0L)
        assertEquals("Okay · —", line)
        assertFalse(line.contains("FF"))
    }

    @Test
    fun `second line appends the estimate when present`() {
        val line = memberSecondLine(member(), showLevel = false, ffEstimate = estimate(1.42), nowMs = 0L)
        assertEquals("Okay · — · FF 1.42", line)
    }

    @Test
    fun `single-column line keeps the estimate after level and position`() {
        val line = memberSecondLine(member(), showLevel = true, ffEstimate = estimate(2.0), nowMs = 0L)
        assertTrue(line.endsWith(" · FF 2.00"))
        assertTrue(line.startsWith("Lvl 5 · Member"))
    }

    @Test
    fun `blank estimate renders no suffix`() {
        val line = memberSecondLine(member(), showLevel = true, ffEstimate = estimate(null), nowMs = 0L)
        assertFalse(line.contains("FF"))
        assertEquals("Lvl 5 · Member · —", line)
    }
}
