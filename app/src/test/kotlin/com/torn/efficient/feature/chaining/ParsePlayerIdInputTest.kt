package com.torn.efficient.feature.chaining

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParsePlayerIdInputTest {

    @Test
    fun `bare id parses`() {
        assertEquals(12345L, parsePlayerIdInput("12345"))
        assertEquals(12345L, parsePlayerIdInput("  12345  "))
    }

    @Test
    fun `profile url parses`() {
        assertEquals(
            2133033L,
            parsePlayerIdInput("https://www.torn.com/profiles.php?XID=2133033"),
        )
    }

    @Test
    fun `attack url parses`() {
        assertEquals(
            2133033L,
            parsePlayerIdInput("https://www.torn.com/loader.php?sid=attack&user2ID=2133033"),
        )
    }

    @Test
    fun `junk returns null`() {
        assertNull(parsePlayerIdInput(""))
        assertNull(parsePlayerIdInput("not a player"))
        assertNull(parsePlayerIdInput("0"))
        assertNull(parsePlayerIdInput("-5"))
    }
}
