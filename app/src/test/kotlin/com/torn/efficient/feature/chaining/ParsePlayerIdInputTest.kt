package com.torn.efficient.feature.chaining

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

class ShuffleSearchTest {

    private fun rows(count: Int) = (1..count).map { id ->
        com.torn.efficient.core.api.model.UserSearchRowDto(id = id.toLong(), name = "Player$id")
    }

    @Test
    fun `sample takes at most the limit with distinct ids drawn from the pool`() {
        val sampled = sampleSearchResults(rows(50), limit = 20, random = kotlin.random.Random(42))
        assertEquals(20, sampled.size)
        assertEquals(20, sampled.map { it.id }.toSet().size)
        assertTrue(sampled.all { it.id in 1L..50L })
    }

    @Test
    fun `sample returns everything when the pool is smaller than the limit`() {
        val sampled = sampleSearchResults(rows(7), limit = 20, random = kotlin.random.Random(42))
        assertEquals(7, sampled.size)
    }

    @Test
    fun `sample dedupes repeated ids across pages`() {
        val pool = rows(10) + rows(10)
        val sampled = sampleSearchResults(pool, limit = 20, random = kotlin.random.Random(42))
        assertEquals(10, sampled.size)
    }

    @Test
    fun `offsets stay within the result range`() {
        val offsets = randomOffsets(total = 10_000L, pageCount = 2, random = kotlin.random.Random(42))
        assertTrue(offsets.isNotEmpty() && offsets.size <= 2)
        assertTrue(offsets.all { it in 0L..(10_000L - 25L) })
    }

    @Test
    fun `offsets collapse to the first page when results fit in one page`() {
        assertEquals(listOf(0L), randomOffsets(total = 25L, pageCount = 2, random = kotlin.random.Random(42)))
        assertEquals(listOf(0L), randomOffsets(total = 3L, pageCount = 2, random = kotlin.random.Random(42)))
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
