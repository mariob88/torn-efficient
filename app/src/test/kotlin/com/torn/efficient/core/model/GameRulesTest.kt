package com.torn.efficient.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** GameRules values are fallbacks only — the API (`bars.*.maximum`, `interval/increment`) is authoritative. */
class GameRulesTest {

    @Test
    fun `max energy tracks level`() {
        assertEquals(1, GameRules.maxEnergy(0))   // clamped to at least 1
        assertEquals(5, GameRules.maxEnergy(5))
        assertEquals(100, GameRules.maxEnergy(100))
    }

    @Test
    fun `max nerve is a positive base value`() {
        assertTrue(GameRules.maxNerve(1) > 0)
        assertEquals(GameRules.maxNerve(1), GameRules.maxNerve(50))
    }

    @Test
    fun `regen constants are positive seconds`() {
        // Issue #92: energy pace is fixed by donator status — donators regen
        // faster (120 s/pt) than free users (180 s/pt); nerve keeps its fallback.
        assertTrue(GameRules.ENERGY_REGEN_SECONDS_DONATOR > 0)
        assertTrue(GameRules.ENERGY_REGEN_SECONDS_FREE > 0)
        assertTrue(GameRules.ENERGY_REGEN_SECONDS_DONATOR < GameRules.ENERGY_REGEN_SECONDS_FREE)
        assertTrue(GameRules.NERVE_REGEN_SECONDS > 0)
    }
}