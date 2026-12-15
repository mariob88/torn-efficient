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

class ParseSearchCursorTest {

    @Test
    fun `extracts cursor from next link`() {
        assertEquals(
            "abc123",
            parseSearchCursor("https://api.torn.com/v2/user/search?filters=level:>=:50&cursor=abc123"),
        )
        assertEquals("xyz", parseSearchCursor("https://api.torn.com/v2/user/search?cursor=xyz&offset=25"))
    }

    @Test
    fun `missing or blank cursor returns null`() {
        assertNull(parseSearchCursor(null))
        assertNull(parseSearchCursor(""))
        assertNull(parseSearchCursor("https://api.torn.com/v2/user/search?offset=25"))
        assertNull(parseSearchCursor("https://api.torn.com/v2/user/search?cursor="))
    }
}
