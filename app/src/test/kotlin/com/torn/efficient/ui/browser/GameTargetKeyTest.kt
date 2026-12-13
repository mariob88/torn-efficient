package com.torn.efficient.ui.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GameTargetKeyTest {

    @Test
    fun `fixed targets round trip`() {
        GameTarget.fixedTargets.forEach { target ->
            assertEquals(target, GameTarget.fromKey(target.key))
        }
    }

    @Test
    fun `entity targets round trip`() {
        val targets = listOf(
            GameTarget.Profile(1),
            GameTarget.Attack(2),
            GameTarget.Bazaar(3),
            GameTarget.FactionProfile(4),
            GameTarget.CompanyProfile(5),
            GameTarget.ItemMarket(),
            GameTarget.ItemMarket(6),
            GameTarget.ForumThread(7),
        )
        targets.forEach { target ->
            assertEquals(target, GameTarget.fromKey(target.key))
        }
    }

    @Test
    fun `unknown keys are ignored`() {
        assertNull(GameTarget.fromKey(null))
        assertNull(GameTarget.fromKey(""))
        assertNull(GameTarget.fromKey("   "))
        assertNull(GameTarget.fromKey("nope"))
        assertNull(GameTarget.fromKey("profile:abc"))
        assertNull(GameTarget.fromKey("profile:"))
        assertNull(GameTarget.fromKey("attack:-"))
        assertNull(GameTarget.fromKey("gym:1"))
    }

    @Test
    fun `fixed faction key does not collide with a faction profile`() {
        assertEquals(GameTarget.Faction, GameTarget.fromKey("faction"))
        assertEquals(GameTarget.FactionProfile(12), GameTarget.fromKey("faction:12"))
    }

    @Test
    fun `missing item id maps back to the market root`() {
        assertEquals(GameTarget.ItemMarket(), GameTarget.fromKey("market:0"))
        assertEquals(GameTarget.ItemMarket(6), GameTarget.fromKey("market:6"))
    }
}
