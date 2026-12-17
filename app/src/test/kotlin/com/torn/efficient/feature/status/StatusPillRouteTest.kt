package com.torn.efficient.feature.status

import com.torn.efficient.core.model.TravelInfo
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.ui.browser.GameTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatusPillRouteTest {

    private val nowMs = 100_000L

    @Test
    fun `in-flight travel pill follows the Travel card destination`() {
        val status = status(
            travel = TravelInfo(destination = "Switzerland", departed = 50L, arrived = 1_000L),
        )
        assertEquals(GameTarget.Home, statusPillTarget(status, nowMs))
        assertEquals(GameTarget.Home, travelTarget(status, nowMs))
    }

    @Test
    fun `expired travel does not count as travelling`() {
        val status = status(
            status = "Okay",
            travel = TravelInfo(destination = "Torn", departed = 1L, arrived = 50L),
        )
        assertNull(statusPillTarget(status, nowMs))
        assertEquals(GameTarget.Travel, travelTarget(status, nowMs))
    }

    @Test
    fun `hospital status opens hospital view`() {
        assertEquals(
            GameTarget.HospitalView,
            statusPillTarget(status(status = "Hospitalized by someone"), nowMs),
        )
    }

    @Test
    fun `jail statuses open jail view`() {
        listOf("In jail", "Jailed", "Busted").forEach { text ->
            assertEquals(GameTarget.JailView, statusPillTarget(status(status = text), nowMs))
        }
    }

    @Test
    fun `free status pill has no link`() {
        assertNull(statusPillTarget(status(status = "Okay"), nowMs))
    }

    private fun status(
        status: String? = "Okay",
        travel: TravelInfo? = null,
    ): UserStatus = UserStatus(
        playerId = 1L,
        name = "Tester",
        level = 1,
        rank = null,
        status = status,
        energy = 0,
        nerve = 0,
        health = 0,
        happy = 0,
        money = 0L,
        chain = 0,
        maxEnergy = 100,
        maxNerve = 50,
        maxHealth = 100,
        maxHappy = 100,
        energyRegenChunkSeconds = 600,
        nerveSecondsPerPoint = 300,
        job = null,
        travel = travel,
        lastUpdated = 0L,
    )
}
