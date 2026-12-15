package com.torn.efficient.core.model

import com.torn.efficient.core.data.db.ChainOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChainSorterTest {

    private fun player(
        name: String,
        state: String? = "Okay",
        until: Long? = null,
        position: Int = 0,
    ) = ChainPlayer(
        targetId = 0L,
        playerId = null,
        name = name,
        level = null,
        factionId = null,
        state = state,
        until = until,
        lastActionStatus = null,
        lastActionAt = null,
        origin = ChainOrigin.MANUAL,
        originRef = null,
        position = position,
    )

    @Test
    fun `ready means state is not an unavailable state`() {
        assertTrue(null.isChainReady())
        assertTrue("Okay".isChainReady())
        assertTrue("okay".isChainReady()) // unknown values count as ready
        listOf("Hospital", "Jail", "Traveling", "Abroad", "Federal", "Fallen", "Dormant", "Awoken")
            .forEach { assertFalse(it, it.isChainReady()) }
    }

    @Test
    fun `groups unknown state as ready`() {
        val grouped = ChainSorter.group(listOf(player("A", state = null), player("B", state = "Jail")))
        assertEquals(listOf("A"), grouped[ChainGroup.READY]?.map { it.name })
        assertEquals(listOf("B"), grouped[ChainGroup.UNAVAILABLE]?.map { it.name })
    }

    @Test
    fun `ready keeps manual position order`() {
        val grouped = ChainSorter.group(
            listOf(
                player("third", position = 2),
                player("first", position = 0),
                player("second", position = 1),
            )
        )
        assertEquals(
            listOf("first", "second", "third"),
            grouped[ChainGroup.READY]?.map { it.name },
        )
    }

    @Test
    fun `unavailable floats soonest to free first and unknown until sinks`() {
        val grouped = ChainSorter.group(
            listOf(
                player("late", state = "Hospital", until = 500),
                player("soon", state = "Jail", until = 100),
                player("unknown", state = "Traveling", until = null),
                player("mid", state = "Abroad", until = 300),
            )
        )
        assertEquals(
            listOf("soon", "mid", "late", "unknown"),
            grouped[ChainGroup.UNAVAILABLE]?.map { it.name },
        )
    }

    @Test
    fun `compare matches group ordering`() {
        val a = player("a", position = 0)
        val b = player("b", position = 1)
        assertTrue(ChainSorter.compare(a, b, ChainGroup.READY) < 0)
        assertTrue(ChainSorter.compare(b, a, ChainGroup.READY) > 0)

        val soon = player("soon", state = "Hospital", until = 10)
        val later = player("later", state = "Hospital", until = 99)
        assertTrue(ChainSorter.compare(soon, later, ChainGroup.UNAVAILABLE) < 0)
        assertTrue(ChainSorter.compare(later, soon, ChainGroup.UNAVAILABLE) > 0)
    }
}
