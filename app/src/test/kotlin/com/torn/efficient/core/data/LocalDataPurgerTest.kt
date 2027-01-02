package com.torn.efficient.core.data

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SEC-11: "Remove key" must leave no player data behind. These tests assert the
 * purge empties every cached table and cancels the background state that could
 * repopulate or surface it.
 */
class LocalDataPurgerTest {

    @Test
    fun `purge empties every table and cancels background state`() = runTest {
        val tables = mutableMapOf(
            "status" to 1,
            "events" to 3,
            "chain_targets" to 2,
            "chain_state" to 1,
            "stocks" to 3,
            "stock_chart_cache" to 2,
            "stock_alerts" to 1,
            "ffscouter_estimates" to 4,
            "avatar_memory_cache" to 2,
        )
        val cancelled = mutableSetOf<String>()
        val purger = LocalDataPurger(
            clearStatus = { tables["status"] = 0 },
            clearEvents = { tables["events"] = 0 },
            clearChain = {
                tables["chain_targets"] = 0
                tables["chain_state"] = 0
            },
            clearStocks = {
                tables["stocks"] = 0
                tables["stock_chart_cache"] = 0
                tables["stock_alerts"] = 0
            },
            clearFfScouter = { tables["ffscouter_estimates"] = 0 },
            clearAvatars = { tables["avatar_memory_cache"] = 0 },
            cancelRefresh = { cancelled += "refresh" },
            clearNotifications = { cancelled += "notifications" },
            cancelTimers = { cancelled += "timers" },
            stopChainWatch = { cancelled += "watch" },
        )

        purger.purge()

        assertTrue("all cached tables must be empty", tables.values.all { it == 0 })
        assertEquals(setOf("refresh", "notifications", "timers", "watch"), cancelled)
    }

    @Test
    fun `purge cancels background work before clearing the cache`() = runTest {
        val calls = mutableListOf<String>()
        val purger = LocalDataPurger(
            clearStatus = { calls += "status" },
            clearEvents = { calls += "events" },
            clearChain = { calls += "chain" },
            clearStocks = { calls += "stocks" },
            clearFfScouter = { calls += "ffscouter" },
            clearAvatars = { calls += "avatars" },
            cancelRefresh = { calls += "refresh" },
            clearNotifications = { calls += "notifications" },
            cancelTimers = { calls += "timers" },
            stopChainWatch = { calls += "watch" },
        )

        purger.purge()

        assertEquals(
            listOf("watch", "refresh", "timers", "notifications", "status", "events", "chain", "stocks", "ffscouter", "avatars"),
            calls,
        )
    }
}
