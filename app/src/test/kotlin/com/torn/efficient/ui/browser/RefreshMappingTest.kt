package com.torn.efficient.ui.browser

import com.torn.efficient.core.data.RefreshScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RefreshMappingTest {

    @Test
    fun `gym refreshes status only`() {
        assertEquals(setOf(RefreshScope.STATUS), GameTarget.Gym.refresh)
    }

    @Test
    fun `attack refreshes status events and chain`() {
        assertEquals(
            setOf(RefreshScope.STATUS, RefreshScope.EVENTS, RefreshScope.CHAIN),
            GameTarget.Attack(1).refresh,
        )
    }

    @Test
    fun `chain refreshes status and chain`() {
        assertEquals(
            setOf(RefreshScope.STATUS, RefreshScope.CHAIN),
            GameTarget.FactionChain.refresh,
        )
    }

    @Test
    fun `stock market page refreshes stocks`() {
        assertEquals(setOf(RefreshScope.STOCKS), GameTarget.StockMarket.refresh)
    }

    @Test
    fun `pages that cannot change local data refresh nothing`() {
        assertTrue(GameTarget.Forums.refresh.isEmpty())
        assertTrue(GameTarget.City.refresh.isEmpty())
        assertTrue(GameTarget.ForumThread(1).refresh.isEmpty())
    }
}
