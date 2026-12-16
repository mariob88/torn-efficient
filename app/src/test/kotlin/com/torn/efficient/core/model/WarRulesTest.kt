package com.torn.efficient.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WarRulesTest {

    private fun member(
        id: Long,
        name: String,
        state: String? = "Okay",
        lastAction: String? = "Online",
        until: Long? = null,
        level: Int = 1,
    ) = WarMember(
        id = id,
        name = name,
        statusState = state,
        lastActionStatus = lastAction,
        statusUntil = until,
        level = level,
    )

    @Test
    fun `status kind separates every state`() {
        assertEquals(MemberStatusKind.HOSPITAL, member(1, "a", state = "Hospital").statusKind())
        assertEquals(MemberStatusKind.JAIL, member(2, "b", state = "Jail").statusKind())
        assertEquals(MemberStatusKind.JAIL, member(3, "c", state = "Federal").statusKind())
        assertEquals(MemberStatusKind.TRAVELING, member(4, "d", state = "Traveling").statusKind())
        assertEquals(MemberStatusKind.TRAVELING, member(5, "e", state = "Abroad").statusKind())
        assertEquals(MemberStatusKind.OTHER, member(6, "f", state = "Awoken").statusKind())
        assertEquals(MemberStatusKind.OTHER, member(7, "g", state = "Dormant").statusKind())
        assertEquals(MemberStatusKind.OTHER, member(8, "h", state = "Fallen").statusKind())
        assertEquals(MemberStatusKind.OTHER, member(9, "i", state = null, lastAction = null).statusKind())
    }

    @Test
    fun `okay members are classified by their last action`() {
        assertEquals(MemberStatusKind.ONLINE, member(1, "a", lastAction = "Online").statusKind())
        assertEquals(MemberStatusKind.IDLE, member(2, "b", lastAction = "Idle").statusKind())
        assertEquals(MemberStatusKind.OFFLINE, member(3, "c", lastAction = "Offline").statusKind())
        assertEquals(MemberStatusKind.OTHER, member(4, "d", lastAction = null).statusKind())
        // A hospital state wins over an online last action.
        assertEquals(
            MemberStatusKind.HOSPITAL,
            member(5, "e", state = "Hospital", lastAction = "Online").statusKind(),
        )
    }

    @Test
    fun `war sorted puts okay first, then hospital by release, then the rest`() {
        val hospitalLate = member(1, "late", state = "Hospital", until = 500)
        val offline = member(2, "offline", lastAction = "Offline")
        val online = member(3, "online", lastAction = "Online")
        val travel = member(4, "travel", state = "Traveling")
        val hospitalSoon = member(5, "soon", state = "Hospital", until = 100)
        val jail = member(6, "jail", state = "Jail")
        val dormant = member(7, "dormant", state = "Dormant")
        val idle = member(8, "idle", lastAction = "Idle")

        val sorted = listOf(
            hospitalLate,
            offline,
            online,
            travel,
            hospitalSoon,
            jail,
            dormant,
            idle,
        ).warSorted()

        assertEquals(
            listOf("online", "idle", "offline", "soon", "late", "travel", "jail", "dormant"),
            sorted.map { it.name },
        )
    }

    @Test
    fun `war sorted breaks ties by level then name`() {
        val low = member(1, "b", level = 10)
        val high = member(2, "c", level = 50)
        val sameLevel = member(3, "a", level = 10)
        val sorted = listOf(low, high, sameLevel).warSorted()
        assertEquals(listOf("c", "a", "b"), sorted.map { it.name })
    }

    @Test
    fun `war sorted stats mode orders by estimate desc, unknowns last`() {
        val big = member(1, "big", level = 1)
        val mid = member(2, "mid", level = 99)
        val small = member(3, "small", level = 50)
        val unknown = member(4, "unknown", lastAction = "Online")
        val stats = mapOf(
            big.id to 5_000_000L,
            mid.id to 1_400_000L,
            small.id to 237_000L,
        )
        val sorted = listOf(unknown, small, big, mid).warSorted(
            statsSort = StatsSortMode.DESC,
            statsOf = { stats[it.id] },
        )
        assertEquals(listOf("big", "mid", "small", "unknown"), sorted.map { it.name })
    }

    @Test
    fun `war sorted stats mode orders by estimate asc, unknowns last`() {
        val big = member(1, "big", level = 1)
        val mid = member(2, "mid", level = 99)
        val small = member(3, "small", level = 50)
        val unknown = member(4, "unknown", lastAction = "Online")
        val stats = mapOf(
            big.id to 5_000_000L,
            mid.id to 1_400_000L,
            small.id to 237_000L,
        )
        val sorted = listOf(unknown, small, big, mid).warSorted(
            statsSort = StatsSortMode.ASC,
            statsOf = { stats[it.id] },
        )
        assertEquals(listOf("small", "mid", "big", "unknown"), sorted.map { it.name })
    }

    @Test
    fun `stats sort cycle goes off desc asc off`() {
        assertEquals(StatsSortMode.DESC, StatsSortMode.OFF.next())
        assertEquals(StatsSortMode.ASC, StatsSortMode.DESC.next())
        assertEquals(StatsSortMode.OFF, StatsSortMode.ASC.next())
    }

    @Test
    fun `war sorted stats mode breaks estimate ties by name`() {
        val b = member(1, "b")
        val a = member(2, "a")
        val sorted = listOf(b, a).warSorted(statsSort = StatsSortMode.DESC, statsOf = { 100L })
        assertEquals(listOf("a", "b"), sorted.map { it.name })
    }

    @Test
    fun `score fraction handles missing, zero and overshoot targets`() {
        assertEquals(0f, scoreFraction(500, null), 0f)
        assertEquals(0f, scoreFraction(500, 0), 0f)
        assertEquals(0f, scoreFraction(500, -10), 0f)
        assertEquals(0.5f, scoreFraction(500, 1000), 0f)
        assertEquals(1f, scoreFraction(1500, 1000), 0f)
        assertEquals(0f, scoreFraction(0, 1000), 0f)
    }

    @Test
    fun `online count only counts okay online members`() {
        val members = listOf(
            member(1, "a", lastAction = "Online"),
            member(2, "b", lastAction = "Idle"),
            member(3, "c", lastAction = "Offline"),
            member(4, "d", state = "Hospital", lastAction = "Online"),
        )
        assertEquals(1, onlineCount(members))
        assertTrue(onlineCount(emptyList()) == 0)
    }
}
