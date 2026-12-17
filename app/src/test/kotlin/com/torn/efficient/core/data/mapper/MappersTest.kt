package com.torn.efficient.core.data.mapper

import com.torn.efficient.core.data.db.EventEntity
import com.torn.efficient.core.data.db.StatusEntity
import com.torn.efficient.core.model.BankInfo
import com.torn.efficient.core.model.BattleStat
import com.torn.efficient.core.model.BattleStats
import com.torn.efficient.core.model.Cooldowns
import com.torn.efficient.core.model.EducationInfo
import com.torn.efficient.core.model.FactionInfo
import com.torn.efficient.core.model.HofInfo
import com.torn.efficient.core.model.JobInfo
import com.torn.efficient.core.model.OrganizedCrimeInfo
import com.torn.efficient.core.model.TornEvent
import com.torn.efficient.core.model.TravelInfo
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.core.model.WarInfo
import com.torn.efficient.core.model.WorkStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MappersTest {

    @Test
    fun `status domain to entity and back`() {
        val status = UserStatus(
            playerId = 7,
            name = "Zoe",
            level = 12,
            rank = "Private",
            avatarUrl = "https://profileimages.torn.com/abc-7.png",
            status = "OK",
            energy = 5,
            nerve = 2,
            health = 90,
            happy = 70,
            money = 999,
            points = 4321,
            addictionPercent = 7,
            chain = 1,
            maxEnergy = 12,
            maxNerve = 10,
            maxHealth = 100,
            maxHappy = 100,
            energyRegenChunkSeconds = 600,
            nerveSecondsPerPoint = 1800,
            job = JobInfo(
                name = "Courier",
                position = "Major",
                points = 12,
                workStats = WorkStats(
                    endurance = 10,
                    intelligence = 20,
                    manualLabor = 30,
                    total = 60,
                ),
            ),
            travel = TravelInfo(destination = "Los Santos", departed = 100, arrived = 200),
            cooldowns = Cooldowns(drugUntil = 1000, medicalUntil = null, boosterUntil = 2000),
            education = EducationInfo(
                courseId = 16,
                courseName = "Ancient Japanese History",
                until = 5000,
            ),
            battleStats = BattleStats(
                strength = BattleStat(100, -20),
                defense = BattleStat(90, 0),
                speed = BattleStat(80, 5),
                dexterity = BattleStat(70, 0),
                total = 340,
            ),
            organizedCrime = OrganizedCrimeInfo(
                name = "Honey Trap",
                difficulty = 5,
                status = "Recruiting",
                readyAt = 6000,
                expiresAt = 7000,
            ),
            faction = FactionInfo(id = 49319, name = "Reprisal", tag = "RPSL", position = "Cadre"),
            war = WarInfo(
                opponentName = "ODYSSEY",
                mode = "Tug of War",
                ourScore = 10,
                theirScore = 20,
                target = 6800,
                start = 8000,
                end = null,
                warId = 5,
                opponentId = 222,
                opponentTag = "FOE",
                rules = listOf("Day War", "50% reduced"),
                ourChain = 12,
                theirChain = 31,
                winnerId = null,
            ),
            bank = BankInfo(amount = 1000, profit = 50, until = 9000, interestRate = 48.5),
            hof = HofInfo(
                attacks = 1131,
                defends = 39,
                battleStatsPosition = 92224,
                rankPosition = 88989,
                levelPosition = 98844,
            ),
            lastUpdated = 12345L,
        )
        val entity = status.toEntity()
        assertEquals(7L, entity.playerId)
        assertEquals("Zoe", entity.name)
        assertEquals(7, entity.addictionPercent)
        assertEquals("https://profileimages.torn.com/abc-7.png", entity.profileImageUrl)
        assertEquals("Courier", entity.jobName)
        assertEquals("Los Santos", entity.travelDestination)
        assertEquals(12, entity.jobPoints)
        assertEquals(60, entity.workTotal)
        assertEquals(1000L, entity.drugUntil)
        assertEquals("Ancient Japanese History", entity.educationCourseName)
        assertEquals(100L, entity.battleStrength)
        assertEquals(-20, entity.battleStrengthModifier)
        assertEquals("Honey Trap", entity.ocName)
        assertEquals(49319L, entity.factionId)
        assertEquals("ODYSSEY", entity.warOpponent)
        assertEquals(5L, entity.warId)
        assertEquals(222L, entity.warOpponentId)
        assertEquals("FOE", entity.warOpponentTag)
        assertEquals(12, entity.warOurChain)
        assertEquals(31, entity.warTheirChain)
        assertTrue(entity.warRules!!.contains("Day War"))
        assertEquals(4321L, entity.points)
        assertEquals(1000L, entity.bankAmount)
        assertEquals(1131L, entity.hofAttacks)
        assertEquals(92224L, entity.hofBattleStatsPosition)
        assertEquals(88989L, entity.hofRankPosition)
        assertEquals(98844L, entity.hofLevelPosition)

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
            maxEnergy = 1, maxNerve = 1, maxHealth = 1, maxHappy = 1,
            energyRegenChunkSeconds = 600, nerveSecondsPerPoint = 1800,
            job = null, travel = null, lastUpdated = 1,
        )
        val entity = status.toEntity()
        assertNull(entity.profileImageUrl)
        assertNull(entity.jobName)
        assertNull(entity.travelDestination)
        val roundTrip = entity.toDomain()
        assertNull(roundTrip.avatarUrl)
        assertNull(roundTrip.addictionPercent)
        assertNull(roundTrip.job)
        assertNull(roundTrip.travel)
        assertNull(roundTrip.cooldowns)
        assertNull(roundTrip.education)
        assertNull(roundTrip.battleStats)
        assertNull(roundTrip.organizedCrime)
        assertNull(roundTrip.faction)
        assertNull(roundTrip.war)
        assertNull(roundTrip.bank)
        assertNull(roundTrip.hof)
    }
}
