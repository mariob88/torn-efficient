package com.torn.efficient.core.data.mapper

import com.torn.efficient.core.data.db.EventEntity
import com.torn.efficient.core.data.db.StatusEntity
import com.torn.efficient.core.model.JobInfo
import com.torn.efficient.core.model.TornEvent
import com.torn.efficient.core.model.TravelInfo
import com.torn.efficient.core.model.UserStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MappersTest {

    @Test
    fun `status domain to entity and back`() {
        val status = UserStatus(
            playerId = 7,
            name = "Zoe",
            level = 12,
            rank = "Private",
            status = "OK",
            energy = 5,
            nerve = 2,
            health = 90,
            happy = 70,
            money = 999,
            chain = 1,
            maxEnergy = 12,
            maxNerve = 10,
            job = JobInfo(name = "Courier", startedAt = 111, remainingSeconds = 30),
            travel = TravelInfo(destination = "Los Santos", departed = 100, arrived = 200),
            lastUpdated = 12345L,
        )
        val entity = status.toEntity()
        assertEquals(7L, entity.playerId)
        assertEquals("Zoe", entity.name)
        assertEquals("Courier", entity.jobName)
        assertEquals("Los Santos", entity.travelDestination)

        val roundTrip = entity.toDomain()
        assertEquals(status, roundTrip)
    }

    @Test
    fun `event round trip`() {
        val event = TornEvent(id = "abc", text = "Attacked X", timestamp = 123L, data = "d")
        val entity = event.toEntity()
        assertEquals("abc", entity.id)
        assertEquals(event, entity.toDomain())
    }

    @Test
    fun `null job and travel map to null`() {
        val status = UserStatus(
            playerId = 1, name = "n", level = 1, rank = null, status = null,
            energy = 0, nerve = 0, health = 0, happy = 0, money = 0, chain = 0,
            maxEnergy = 1, maxNerve = 1, job = null, travel = null, lastUpdated = 1,
        )
        val entity = status.toEntity()
        assertNull(entity.jobName)
        assertNull(entity.travelDestination)
        assertNull(entity.toDomain().job)
        assertNull(entity.toDomain().travel)
    }
}