package com.torn.efficient.core.api

import com.torn.efficient.core.api.model.UserIconDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Issue #107: the exact addiction percentage lives in the brain icon's
 * tooltip text; tier ranges must never be turned into a fake exact value.
 */
class AddictionParserTest {

    private fun icon(title: String? = null, description: String? = null) =
        UserIconDto(id = 57, title = title, description = description)

    @Test
    fun `exact percentage in the description wins`() {
        val icons = listOf(
            icon(title = "Drug Addiction", description = "Your battle stats in combat are slightly reduced (5%)"),
        )
        assertEquals(5, parseAddictionPercent(icons))
    }

    @Test
    fun `description is preferred over a ranged title`() {
        val icons = listOf(
            icon(
                title = "Drug addiction (1-4%)",
                description = "Your battle stats in combat are slightly reduced (2%)",
            ),
        )
        assertEquals(2, parseAddictionPercent(icons))
    }

    @Test
    fun `falls back to the title when the description has no percentage`() {
        val icons = listOf(
            icon(title = "Minor drug addiction -1% to battle stats", description = null),
        )
        assertEquals(1, parseAddictionPercent(icons))
    }

    @Test
    fun `tier range only yields null`() {
        val icons = listOf(icon(title = "Drug addiction (10-19%)", description = null))
        assertNull(parseAddictionPercent(icons))
    }

    @Test
    fun `open-ended tier yields null`() {
        val icons = listOf(icon(title = "Drug addiction (30%+)", description = null))
        assertNull(parseAddictionPercent(icons))
    }

    @Test
    fun `range in the description yields null even when the title has a number`() {
        val icons = listOf(
            icon(title = "Drug Addiction", description = "Drug addiction (1-4%)"),
        )
        assertNull(parseAddictionPercent(icons))
    }

    @Test
    fun `non-addiction icons are ignored`() {
        val icons = listOf(
            icon(title = "Xanax", description = "Drug cooldown 6 hours"),
            icon(title = "Drug Addiction", description = "reduced (3%)"),
        )
        assertEquals(3, parseAddictionPercent(icons))
    }

    @Test
    fun `missing icons, missing addiction icon and malformed text yield null`() {
        assertNull(parseAddictionPercent(null))
        assertNull(parseAddictionPercent(emptyList()))
        assertNull(parseAddictionPercent(listOf(icon(title = "Xanax"))))
        assertNull(parseAddictionPercent(listOf(icon(title = "Drug Addiction", description = "no number here"))))
    }

    @Test
    fun `decimal percentages round to the nearest whole percent`() {
        val icons = listOf(
            icon(title = "Drug Addiction", description = "slightly reduced (3.6%)"),
        )
        assertEquals(4, parseAddictionPercent(icons))
    }
}