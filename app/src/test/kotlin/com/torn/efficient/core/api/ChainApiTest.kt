package com.torn.efficient.core.api

import com.torn.efficient.core.api.model.ChainDto
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Decode + request-shape tests for the six chain-watcher endpoints added in
 * `feature/chain-api-layer`. Fixtures are redacted copies of live v2 captures
 * taken 2026-12-15 (plan §2.8): ids/names/faction names are fake, structure
 * is verbatim (including fields the DTOs deliberately ignore).
 */
class ChainApiTest {

    private fun mockClient(body: String, urlCaptor: MutableList<String>? = null) =
        HttpClient(MockEngine) {
            install(ContentNegotiation) { json(TornJson) }
            expectSuccess = false
            engine {
                addHandler { req ->
                    urlCaptor?.add(req.url.toString())
                    respond(
                        content = body,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            }
        }

    private fun newGovernor(scope: CoroutineScope) =
        RateGovernor(callsPerMinute = 600, scope = scope, clock = { 0L })

    /** Live idle-chain shape: placeholder `max:10`, `end` is the request time. */
    private val factionChainJson = """
        {"chain":{"id":0,"current":0,"max":10,"timeout":0,"modifier":1,"cooldown":0,"start":0,"end":1797330305}}
    """.trimIndent()

    /** Redacted `user/list` capture — note the nullable `faction_id`. */
    private val userListJson = """
        {
          "list": [
            {
              "id": 1111111,
              "name": "TestTargetOne",
              "level": 20,
              "faction_id": null,
              "status": {"description": "Okay", "details": null, "state": "Okay", "color": "green", "until": null},
              "last_action": {"status": "Offline", "timestamp": 1759646356, "relative": "436 days ago"}
            },
            {
              "id": 1111112,
              "name": "TestTargetTwo",
              "level": 45,
              "faction_id": 50001,
              "status": {"description": "Okay", "details": null, "state": "Okay", "color": "green", "until": null},
              "last_action": {"status": "Online", "timestamp": 1797330019, "relative": "0 minutes ago"}
            }
          ],
          "_metadata": {"links": {"prev": null, "next": null}, "total": 2}
        }
    """.trimIndent()

    /** Redacted `faction/<id>/members` capture — extra fields prove leniency. */
    private val factionMembersJson = """
        {
          "members": [
            {
              "id": 1111113,
              "name": "TestMemberOne",
              "level": 100,
              "days_in_faction": 175,
              "last_action": {"status": "Offline", "timestamp": 1797330019, "relative": "4 minutes ago"},
              "status": {"description": "Okay", "details": null, "state": "Okay", "color": "green", "until": null},
              "revive_setting": "Unknown",
              "position": "Executioner",
              "is_revivable": false,
              "is_on_wall": false,
              "is_in_oc": true,
              "has_early_discharge": false
            }
          ]
        }
    """.trimIndent()

    /** Redacted `faction/search` capture. */
    private val factionSearchJson = """
        {
          "search": [
            {
              "id": 50001,
              "name": "Test Faction",
              "respect": 1367319,
              "members": 23,
              "members_max": 5,
              "leader": {"id": 1111114, "name": "TestLeader"},
              "co_leader": {"id": 1111115, "name": "TestCoLeader"},
              "image": "https://factionimages.torn.com/00000000-0000-0000-0000-000000000000",
              "tag_image": "https://factiontags.torn.com/50001-000000.png",
              "tag": "TEST",
              "is_destroyed": false,
              "is_recruiting": true
            }
          ],
          "_metadata": {"links": {"prev": null, "next": null}, "total": 1}
        }
    """.trimIndent()

    /** Redacted `user/search` capture — rows carry `online`, no status object. */
    private val userSearchJson = """
        {
          "search": [
            {
              "id": 1111116,
              "name": "TestSearchOne",
              "level": 70,
              "online": "Idle",
              "faction_id": 50001,
              "icons": [
                {"id": 6, "title": "Male", "description": null},
                {"id": 3, "title": "Donator", "description": null}
              ]
            },
            {
              "id": 1111117,
              "name": "TestSearchTwo",
              "level": 12,
              "online": "Offline",
              "faction_id": null,
              "icons": []
            }
          ],
          "_metadata": {"links": {"prev": null, "next": "https://api.torn.com/v2/user/search?cursor=abc"}, "total": 60164}
        }
    """.trimIndent()

    /** Redacted `user/<id>/basic` capture. */
    private val userBasicJson = """
        {
          "profile": {
            "id": 1111116,
            "name": "TestSearchOne",
            "level": 70,
            "gender": "Male",
            "status": {"description": "Okay", "details": null, "state": "Okay", "color": "green", "until": null}
          }
        }
    """.trimIndent()

    private fun withApi(body: String, block: suspend (TornApiV2, MutableList<String>) -> Unit) {
        runTest {
            val scope = backgroundScope
            val governor = newGovernor(scope)
            governor.start()
            try {
                val urls = mutableListOf<String>()
                val api = TornApiV2(
                    keyProvider = { "secret-key" },
                    governor = governor,
                    scope = scope,
                    client = mockClient(body, urls),
                )
                block(api, urls)
            } finally {
                governor.stop()
            }
        }
    }

    @Test
    fun `getFactionChain decodes the idle chain shape`() = withApi(factionChainJson) { api, urls ->
        val chain: ChainDto? = api.getFactionChain(50001)
        assertNotNull(chain)
        assertEquals(0, chain?.id)
        assertEquals(0, chain?.current)
        assertEquals(10, chain?.max)
        assertEquals(0, chain?.timeout)
        assertEquals(1.0, chain?.modifier)
        assertEquals(0, chain?.cooldown)
        assertEquals(0L, chain?.start)
        assertEquals(1797330305L, chain?.end)

        val url = urls.single()
        assertTrue(url, url.startsWith("https://api.torn.com/v2/faction/50001/chain?"))
        assertTrue(url, url.contains("comment=torn-efficient"))
        assertTrue(url, url.endsWith("&key=secret-key"))
    }

    @Test
    fun `getUserList decodes rows with nullable faction_id and metadata`() = withApi(userListJson) { api, urls ->
        val rows = api.getUserList("Targets")
        assertEquals(2, rows.size)
        assertEquals(1111111L, rows[0].id)
        assertEquals("TestTargetOne", rows[0].name)
        assertNull(rows[0].faction_id)
        assertEquals("Okay", rows[0].status?.state)
        assertEquals("Offline", rows[0].last_action?.status)
        assertEquals(50001L, rows[1].faction_id)

        val url = urls.single()
        assertTrue(url, url.startsWith("https://api.torn.com/v2/user/list?"))
        assertTrue(url, url.contains("cat=Targets"))
        assertTrue(url, url.contains("comment=torn-efficient"))
        assertTrue(url, url.endsWith("&key=secret-key"))
    }

    @Test
    fun `getFactionMembers decodes member rows leniently`() = withApi(factionMembersJson) { api, urls ->
        val members = api.getFactionMembers(50001)
        assertEquals(1, members.size)
        assertEquals(1111113L, members[0].id)
        assertEquals("TestMemberOne", members[0].name)
        assertEquals("Executioner", members[0].position)
        assertEquals(175, members[0].days_in_faction)
        assertEquals("Okay", members[0].status?.state)
        assertEquals("Offline", members[0].last_action?.status)

        val url = urls.single()
        assertTrue(url, url.startsWith("https://api.torn.com/v2/faction/50001/members?"))
        assertTrue(url, url.contains("comment=torn-efficient"))
        assertTrue(url, url.endsWith("&key=secret-key"))
    }

    @Test
    fun `getFactionSearch decodes the search envelope`() = withApi(factionSearchJson) { api, urls ->
        val factions = api.getFactionSearch("Test Faction")
        assertEquals(1, factions.size)
        assertEquals(50001L, factions[0].id)
        assertEquals("Test Faction", factions[0].name)
        assertEquals("TEST", factions[0].tag)
        assertEquals(23, factions[0].members)
        assertEquals("TestLeader", factions[0].leader?.name)
        assertEquals(true, factions[0].is_recruiting)

        val url = urls.single()
        assertTrue(url, url.startsWith("https://api.torn.com/v2/faction/search?"))
        val decoded = java.net.URLDecoder.decode(url, "UTF-8")
        assertTrue(url, decoded.contains("name=Test Faction"))
        assertTrue(url, decoded.contains("comment=torn-efficient"))
        assertTrue(url, url.endsWith("&key=secret-key"))
    }

    @Test
    fun `searchUsers builds the filters parameter from the query`() = withApi(userSearchJson) { api, urls ->
        val response = api.searchUsers(
            SearchFilters.Query(
                name = "Test",
                relationship = SearchFilters.Relationship.IN_HOSPITAL,
                gender = SearchFilters.Gender.MALE,
                dynamic = listOf(SearchFilters.Dynamic(SearchFilters.DynamicField.LEVEL, SearchFilters.DynamicOp.GE, 50)),
                factionIds = listOf(50001L, 50002L),
            ),
        )
        assertEquals(2, response.search?.size)
        assertEquals(1111116L, response.search?.get(0)?.id)
        assertEquals("Idle", response.search?.get(0)?.online)
        assertNull(response.search?.get(1)?.faction_id)
        assertEquals(60164L, response.metadata?.total)

        val url = urls.single()
        assertTrue(url, url.startsWith("https://api.torn.com/v2/user/search?"))
        assertTrue(url, url.contains("name=Test"))
        // Ktor percent-encodes the filter grammar characters; compare the decoded form.
        val decoded = java.net.URLDecoder.decode(url, "UTF-8")
        assertTrue(url, decoded.contains("filters=inHospital,male,level:>=:50,factions:50001;50002"))
        assertTrue(url, url.contains("comment=torn-efficient"))
        assertTrue(url, url.endsWith("&key=secret-key"))
    }

    @Test
    fun `searchUsers omits the filters parameter for an empty query`() = withApi(userSearchJson) { api, urls ->
        api.searchUsers(SearchFilters.Query())
        val url = urls.single()
        assertTrue(url, !url.contains("filters="))
        assertTrue(url, !url.contains("name="))
        assertTrue(url, url.contains("comment=torn-efficient"))
    }

    @Test
    fun `searchUsers forwards offset for name searches and cursor for nameless ones`() = withApi(userSearchJson) { api, urls ->
        api.searchUsers(SearchFilters.Query(name = "Test", offset = 25L))
        api.searchUsers(SearchFilters.Query(cursor = "abc123"))
        val (byOffset, byCursor) = urls
        assertTrue(byOffset, byOffset.contains("offset=25"))
        assertTrue(byOffset, !byOffset.contains("cursor="))
        assertTrue(byCursor, byCursor.contains("cursor=abc123"))
        assertTrue(byCursor, !byCursor.contains("offset="))
    }

    @Test
    fun `getUserBasic decodes the single-player status block`() = withApi(userBasicJson) { api, urls ->
        val profile = api.getUserBasic(1111116)
        assertNotNull(profile)
        assertEquals(1111116L, profile?.id)
        assertEquals("TestSearchOne", profile?.name)
        assertEquals(70, profile?.level)
        assertEquals("Male", profile?.gender)
        assertEquals("Okay", profile?.status?.state)

        val url = urls.single()
        assertTrue(url, url.startsWith("https://api.torn.com/v2/user/1111116/basic?"))
        assertTrue(url, url.contains("comment=torn-efficient"))
        assertTrue(url, url.endsWith("&key=secret-key"))
    }

    @Test
    fun `a missing key fails every new endpoint with InvalidKeyException`() = runTest {
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        try {
            val api = TornApiV2(
                keyProvider = { null },
                governor = governor,
                scope = scope,
                client = mockClient("{}"),
            )
            val results = listOf(
                runCatching { api.getFactionChain(50001) },
                runCatching { api.getUserList("Targets") },
                runCatching { api.getFactionMembers(50001) },
                runCatching { api.getFactionSearch("x") },
                runCatching { api.searchUsers(SearchFilters.Query()) },
                runCatching { api.getUserBasic(1L) },
            )
            results.forEach { result ->
                assertTrue(result.exceptionOrNull() is InvalidKeyException)
            }
        } finally {
            governor.stop()
        }
    }
}
