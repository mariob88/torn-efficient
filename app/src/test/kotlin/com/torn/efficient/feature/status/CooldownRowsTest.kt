package com.torn.efficient.feature.status

import com.torn.efficient.core.model.Cooldowns
import com.torn.efficient.core.model.EducationInfo
import com.torn.efficient.core.model.OrganizedCrimeInfo
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.ui.browser.GameTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CooldownRowsTest {

    private val nowMs = 100_000L

    @Test
    fun `medical and booster cooldowns render without a single-tap target`() {
        val rows = buildCooldownRows(
            status(
                cooldowns = Cooldowns(
                    drugUntil = 500L,
                    medicalUntil = 300L,
                    boosterUntil = 400L,
                ),
            ),
            nowMs,
        )

        assertEquals(listOf("Drug", "Medical", "Booster"), rows.map { it.title })
        assertEquals(GameTarget.Items, rows[0].target)
        assertNull(rows[1].target)
        assertNull(rows[2].target)
    }

    @Test
    fun `expired and missing cooldowns are omitted`() {
        val rows = buildCooldownRows(
            status(
                cooldowns = Cooldowns(
                    drugUntil = 100L,
                    medicalUntil = 100L,
                    boosterUntil = null,
                ),
            ),
            nowMs,
        )
        assertEquals(emptyList<String>(), rows.map { it.title })
    }

    @Test
    fun `education and organized crime keep their existing targets`() {
        val rows = buildCooldownRows(
            status(
                education = EducationInfo(courseId = 16, courseName = "History", until = 500L),
                organizedCrime = OrganizedCrimeInfo(
                    name = "Honey Trap",
                    difficulty = 5,
                    status = "Recruiting",
                    readyAt = 600L,
                ),
            ),
            nowMs,
        )

        assertEquals(listOf("Education", "Organized crime"), rows.map { it.title })
        assertEquals(GameTarget.Education, rows[0].target)
        assertEquals(GameTarget.FactionCrimes, rows[1].target)
    }

    @Test
    fun `collapsed cooldowns show at most the first three rows`() {
        val rows = (1..5).map { index ->
            TimerRow("Row $index", null, nowMs + index * 1_000L, target = null)
        }

        assertEquals(
            listOf("Row 1", "Row 2", "Row 3"),
            visibleCooldownRows(rows, expanded = false).map { it.title },
        )
        assertEquals(rows, visibleCooldownRows(rows, expanded = true))
        assertEquals(rows.take(3), visibleCooldownRows(rows.take(3), expanded = false))
    }

    private fun status(
        cooldowns: Cooldowns? = null,
        education: EducationInfo? = null,
        organizedCrime: OrganizedCrimeInfo? = null,
    ): UserStatus = UserStatus(
        playerId = 1L,
        name = "Tester",
        level = 1,
        rank = null,
        status = "Okay",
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
        travel = null,
        cooldowns = cooldowns,
        education = education,
        organizedCrime = organizedCrime,
        lastUpdated = 0L,
    )
}
