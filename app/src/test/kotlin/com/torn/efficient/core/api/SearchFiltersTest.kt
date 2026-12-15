package com.torn.efficient.core.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-builder tests for the `user/search` filter grammar (plan §2.4).
 * The grammar is: one relationship token, one last-action token, one gender
 * token, 0..n dynamic `field:op:value` tokens, and an optional semicolon-joined
 * `factions:id;id` token — all comma-joined.
 */
class SearchFiltersTest {

    @Test
    fun `empty query builds an empty string`() {
        assertEquals("", SearchFilters.build(SearchFilters.Query()))
    }

    @Test
    fun `each fixed group contributes exactly one token in stable order`() {
        val built = SearchFilters.build(
            SearchFilters.Query(
                relationship = SearchFilters.Relationship.NOT_IN_JAIL,
                lastAction = SearchFilters.LastAction.DAY_AGO,
                gender = SearchFilters.Gender.FEMALE,
            ),
        )
        assertEquals("notInJail,lastActionDayAgo,female", built)
    }

    @Test
    fun `dynamic filters are appended after the fixed groups`() {
        val built = SearchFilters.build(
            SearchFilters.Query(
                dynamic = listOf(
                    SearchFilters.Dynamic(SearchFilters.DynamicField.LEVEL, SearchFilters.DynamicOp.GE, 50),
                    SearchFilters.Dynamic(SearchFilters.DynamicField.DAYS_OLD, SearchFilters.DynamicOp.LE, 365),
                    SearchFilters.Dynamic(SearchFilters.DynamicField.OFFENCES, SearchFilters.DynamicOp.EQ, 0),
                ),
            ),
        )
        assertEquals("level:>=:50,daysOld:<=:365,offences:=:0", built)
    }

    @Test
    fun `faction ids are semicolon-joined into one token`() {
        val built = SearchFilters.build(
            SearchFilters.Query(factionIds = listOf(50001L, 50002L, 50003L)),
        )
        assertEquals("factions:50001;50002;50003", built)
    }

    @Test
    fun `a full query joins every group with commas`() {
        val built = SearchFilters.build(
            SearchFilters.Query(
                relationship = SearchFilters.Relationship.IN_HOSPITAL,
                lastAction = SearchFilters.LastAction.NOW,
                gender = SearchFilters.Gender.ENBY,
                dynamic = listOf(SearchFilters.Dynamic(SearchFilters.DynamicField.LEVEL, SearchFilters.DynamicOp.GT, 10)),
                factionIds = listOf(7L),
            ),
        )
        assertEquals("inHospital,lastActionNow,enby,level:>:10,factions:7", built)
    }

    @Test
    fun `negative dynamic values are dropped — the grammar only allows digits`() {
        val built = SearchFilters.build(
            SearchFilters.Query(
                dynamic = listOf(
                    SearchFilters.Dynamic(SearchFilters.DynamicField.LEVEL, SearchFilters.DynamicOp.GE, -1),
                    SearchFilters.Dynamic(SearchFilters.DynamicField.OFFENCES, SearchFilters.DynamicOp.LT, 5),
                ),
            ),
        )
        assertEquals("offences:<:5", built)
    }

    @Test
    fun `the dynamic regex accepts every documented operator`() {
        listOf(
            "level:=:50",
            "level:!=:50",
            "level:<:50",
            "level:<=:50",
            "level:>=:50",
            "level:>:50",
            "daysOld:>=:1",
            "offences:=:0",
        ).forEach { token ->
            assertTrue(token, SearchFilters.isValidDynamic(token))
            assertNotNullParts(token)
        }
    }

    @Test
    fun `the dynamic regex rejects malformed tokens`() {
        listOf(
            "",
            "level:>=",
            "level:=>:50",
            "level:>=:abc",
            "level:>=:-5",
            "levels:>=:50",
            "level:~=50",
            "level:>=:50,extra",
            "factions:1;2",
        ).forEach { token ->
            assertFalse(token, SearchFilters.isValidDynamic(token))
            assertNull(token, SearchFilters.parseDynamic(token))
        }
    }

    @Test
    fun `parseDynamic round-trips every operator`() {
        val tokens = listOf(
            "level:=:50",
            "level:!=:50",
            "level:<:50",
            "level:<=:50",
            "level:>=:50",
            "level:>:50",
        )
        tokens.forEach { token ->
            val parsed = SearchFilters.parseDynamic(token)
            assertNotNullParts(token, parsed)
            assertEquals(token, parsed?.token())
        }
    }

    @Test
    fun `parseDynamic rejects what isValidDynamic rejects`() {
        listOf("factions:1;2", "level:>=:-1", "bogus").forEach { token ->
            assertFalse(token, SearchFilters.isValidDynamic(token))
            assertNull(token, SearchFilters.parseDynamic(token))
        }
    }

    @Test
    fun `the factions regex accepts semicolon lists and rejects everything else`() {
        assertTrue(SearchFilters.isValidFactions("factions:1"))
        assertTrue(SearchFilters.isValidFactions("factions:1;2;3"))
        assertFalse(SearchFilters.isValidFactions("factions:"))
        assertFalse(SearchFilters.isValidFactions("factions:1;abc"))
        assertFalse(SearchFilters.isValidFactions("factions:1,2"))
        assertFalse(SearchFilters.isValidFactions("level:>=:1"))
    }

    @Test
    fun `every enum token is unique within its group`() {
        val relationships = SearchFilters.Relationship.entries.map { it.token }
        assertEquals(relationships.size, relationships.distinct().size)
        val lastActions = SearchFilters.LastAction.entries.map { it.token }
        assertEquals(lastActions.size, lastActions.distinct().size)
        val genders = SearchFilters.Gender.entries.map { it.token }
        assertEquals(genders.size, genders.distinct().size)
    }

    @Test
    fun `query persistence round-trips the filter fields`() {
        val query = SearchFilters.Query(
            name = "berlih",
            relationship = SearchFilters.Relationship.NOT_IN_HOSPITAL,
            lastAction = SearchFilters.LastAction.WEEK_AGO,
            gender = SearchFilters.Gender.ENBY,
            dynamic = listOf(
                SearchFilters.Dynamic(SearchFilters.DynamicField.LEVEL, SearchFilters.DynamicOp.GE, 50),
                SearchFilters.Dynamic(SearchFilters.DynamicField.DAYS_OLD, SearchFilters.DynamicOp.LE, 3000),
                SearchFilters.Dynamic(SearchFilters.DynamicField.OFFENCES, SearchFilters.DynamicOp.GT, 2),
            ),
            factionIds = listOf(49319L, 123L),
        )
        assertEquals(query, SearchFilters.decodeQuery(SearchFilters.encodeQuery(query)))
    }

    @Test
    fun `paging state is not persisted`() {
        val decoded = SearchFilters.decodeQuery(
            SearchFilters.encodeQuery(
                SearchFilters.Query(name = "x", offset = 50L, cursor = "abc")
            )
        )
        assertEquals(0L, decoded?.offset)
        assertNull(decoded?.cursor)
    }

    @Test
    fun `decode rejects malformed json and unknown enum names`() {
        assertNull(SearchFilters.decodeQuery(""))
        assertNull(SearchFilters.decodeQuery("not json"))
        assertNull(SearchFilters.decodeQuery("""{"relationship":"BOGUS"}"""))
        assertNull(SearchFilters.decodeQuery("""{"dynamic":[{"field":"level","op":"??","value":1}]}"""))
    }

    private fun assertNotNullParts(token: String, parsed: SearchFilters.Dynamic? = null) {
        val value = parsed ?: SearchFilters.parseDynamic(token)
        assertTrue(token, value != null)
        assertTrue(token, (value?.value ?: -1) >= 0)
    }
}
