package com.torn.efficient.feature.status

import com.torn.efficient.core.model.WarMember
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [memberSecondLine] carries no FF text of its own anymore — the estimate
 * renders as the [com.torn.efficient.ui.components.FfBadge] box beside the
 * line (ADR-009), so the line must never contain an "FF" suffix.
 */
class MemberSecondLineTest {

    private fun member(
        id: Long = 1,
        name: String = "Member",
        level: Int = 5,
        position: String? = "Member",
        state: String = "Okay",
    ) = WarMember(id = id, name = name, level = level, position = position, statusState = state)

    @Test
    fun `second line has no FF suffix`() {
        val line = memberSecondLine(member(), showLevel = false, nowMs = 0L)
        assertEquals("Okay · —", line)
        assertFalse(line.contains("FF"))
    }

    @Test
    fun `single-column line keeps level and position`() {
        val line = memberSecondLine(member(), showLevel = true, nowMs = 0L)
        assertTrue(line.startsWith("Lvl 5 · Member"))
        assertFalse(line.contains("FF"))
    }

    @Test
    fun `hospital members show the release countdown instead of position`() {
        val line = memberSecondLine(member(state = "Hospital"), showLevel = true, nowMs = 0L)
        assertEquals("Lvl 5 · Hospital", line)
    }
}
