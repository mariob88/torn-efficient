package com.torn.efficient.core.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class TornApiV2Test {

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

    /**
     * A real (redacted) v2 `user` response for the full status selection —
     * same shapes as live captures from the API.
     */
    private val v2StatusJson = """
        {
          "profile": {
            "id": 1500918,
            "name": "berlih",
            "level": 34,
            "gender": "male",
            "status": {
              "description": "Traveling from Torn to UAE",
              "details": null,
              "state": "travel",
              "color": "#1976d2"
            }
          },
          "bars": {
            "energy": {"current": 400, "maximum": 150, "increment": 5, "interval": 600, "tick_time": 28, "full_time": 6000},
            "nerve": {"current": 8, "maximum": 45, "increment": 1, "interval": 300, "tick_time": 260, "full_time": 13500},
            "happy": {"current": 5025, "maximum": 5025, "increment": 5, "interval": 900, "tick_time": 580, "full_time": 9000},
            "life": {"current": 1575, "maximum": 1575, "increment": 94, "interval": 300, "tick_time": 19, "full_time": 5000},
            "chain": {"id": 1, "current": 10, "max": 10}
          },
          "travel": {
            "destination": "UAE",
            "method": "ship",
            "departed_at": 1790821379,
            "arrival_at": 1791775379,
            "time_left": 953973
          },
          "job": {"type": "job", "name": "Army", "position": "Major"},
          "money": {
            "points": 903129,
            "wallet": 4572930,
            "city_bank": {
              "amount": 155716194,
              "profit": 23686184,
              "duration": 90,
              "interest_rate": 48.5,
              "invested_at": 1794928359,
              "until": 1802704359
            }
          },
          "jobpoints": {
            "jobs": {"army": 0, "casino": 5, "education": 5, "grocer": 5, "law": 5, "medical": 5},
            "companies": []
          },
          "workstats": {"endurance": 2485, "intelligence": 2030, "manual_labor": 4044, "total": 8559},
          "cooldowns": {"drug": 26308, "medical": 0, "booster": 0},
          "education": {"complete": [14, 15], "current": {"id": 16, "until": 1797314829}},
          "battlestats": {
            "strength": {"value": 240081, "modifier": -20, "modifiers": [{"effect": "-25% to Strength from Drug", "value": -25, "type": "Drug"}]},
            "defense": {"value": 220670, "modifier": -20, "modifiers": []},
            "speed": {"value": 226715, "modifier": -20, "modifiers": []},
            "dexterity": {"value": 233042, "modifier": 5, "modifiers": []},
            "total": 920508
          },
          "organizedcrimes": [
            {"id": 1, "name": "Old Crime", "difficulty": 5, "status": "Completed", "ready_at": null, "expired_at": 4102444800},
            {"id": 2, "name": "Honey Trap", "difficulty": 5, "status": "Recruiting", "created_at": 1796149352, "planning_at": null, "executed_at": null, "ready_at": null, "expired_at": 4102444800},
            {"id": 3, "name": "Best of the Lot", "difficulty": 2, "status": "Recruiting", "created_at": 1796149345, "planning_at": 1796123017, "executed_at": null, "ready_at": 4102440000, "expired_at": 4102444800}
          ],
          "faction": {"id": 49319, "name": "Reprisal", "tag": "RPSL", "position": "Cadre", "days_in_faction": 141},
          "hof": {
            "attacks": {"value": 1131, "rank": 83144},
            "defends": {"value": 39, "rank": 170648},
            "battle_stats": {"value": 920508, "rank": 92224},
            "rank": {"value": 15, "rank": 88989},
            "level": {"value": 34, "rank": 98844}
          }
        }
    """.trimIndent()

    private val rankedWarsJson = """
        {
          "rankedwars": [
            {
              "id": 1, "start": 1700000000, "end": 1700086400, "target": 1000, "winner": 111,
              "template": {"mode": "Tug of War", "rules": []},
              "factions": [
                {"id": 111, "name": "Us", "score": 1200, "chain": 0},
                {"id": 222, "name": "Them", "score": 900, "chain": 0}
              ]
            },
            {
              "id": 2, "start": 4102444800, "end": 0, "target": 6800, "winner": null,
              "template": {"mode": "Tug of War", "rules": ["Day War"]},
              "factions": [
                {"id": 111, "name": "Us", "score": 0, "chain": 0},
                {"id": 222, "name": "ODYSSEY", "score": 0, "chain": 0}
              ]
            }
          ]
        }
    """.trimIndent()

    private val ownFactionBundleJson = """
        {
          "basic": {
            "id": 111, "name": "Crimson Blades", "tag": "CB", "respect": 1200,
            "rank": {"level": 3, "name": "Gold", "division": 1, "position": 4},
            "members": 12, "capacity": 50, "best_chain": 84, "days_old": 900
          },
          "members": [
            {
              "id": 1, "name": "Ghost", "position": "Leader", "level": 42,
              "days_in_faction": 214, "is_revivable": true, "is_on_wall": true,
              "has_early_discharge": false,
              "last_action": {"status": "Online", "timestamp": 1700000000, "relative": "2 minutes ago"},
              "status": {"state": "Okay", "description": "Okay", "until": 0, "color": "green"}
            },
            {
              "id": 2, "name": "Viper", "level": 38,
              "status": {"state": "Hospital", "description": "In hospital", "until": 1700000450, "color": "red"}
            }
          ],
          "chain": {
            "current": 12, "max": 100, "timeout": 65, "modifier": 1.5,
            "cooldown": 0, "start": 1700000000, "end": 0
          },
          "rankedwars": [
            {
              "id": 5, "start": 1699990000, "end": 0, "target": 10000, "winner": null,
              "template": {"mode": "Tug of War", "rules": ["Day War"]},
              "factions": [
                {"id": 111, "name": "Crimson Blades", "score": 3420, "chain": 12},
                {"id": 222, "name": "Fallen Ones", "score": 5100, "chain": 31}
              ]
            }
          ]
        }
    """.trimIndent()

    private val enemyFactionBundleJson = """
        {
          "basic": {
            "id": 222, "name": "Fallen Ones", "tag": "FOE",
            "members": 14, "capacity": 50, "best_chain": 120, "days_old": 500
          },
          "members": [
            {
              "id": 3, "name": "Reaper", "level": 51, "is_revivable": false,
              "last_action": {"status": "Offline", "timestamp": 1699999000},
              "status": {"state": "Hospital", "until": 1700000080}
            }
          ],
          "chain": {"current": 31, "max": 100, "timeout": 42, "modifier": 1.0}
        }
    """.trimIndent()

    private val playerProfileJson = """
        {
          "profile": {
            "id": 1, "name": "Ghost", "level": 42, "rank": "Hitman", "title": "The Ghost",
            "age": 1204, "faction_id": 111, "revivable": true,
            "status": {"state": "Okay", "description": "Okay", "until": 0},
            "last_action": {"status": "Online", "timestamp": 1700000000, "relative": "2 minutes ago"},
            "awards": 37, "friends": 12, "enemies": 4,
            "life": {"current": 100, "maximum": 100}
          }
        }
    """.trimIndent()

    private val educationCoursesJson = """
        {
          "education": [
            {
              "name": "History",
              "courses": [
                {"id": 14, "code": "HIS1140", "name": "Introduction to History", "duration": 604800},
                {"id": 16, "code": "HIS2160", "name": "Ancient Japanese History", "duration": 1814400}
              ]
            }
          ]
        }
    """.trimIndent()
    private fun statusJsonWithDonatorStatus(donatorStatus: String?): String {
        val field = donatorStatus?.let { ", \"donator_status\": \"$it\"" } ?: ""
        return """{"profile":{"id":1,"name":"tester","level":10$field},"bars":{"energy":{"current":1,"maximum":10,"increment":5,"interval":600}}}"""
    }

    private suspend fun energyPaceOf(json: String, scope: kotlinx.coroutines.CoroutineScope, governor: RateGovernor): Int {
        val api = TornApiV2(
            keyProvider = { "secret-key" },
            governor = governor,
            scope = scope,
            client = mockClient(json),
        )
        return api.getStatus().energyRegenChunkSeconds
    }

    private fun newGovernor(scope: kotlinx.coroutines.CoroutineScope) =
        RateGovernor(callsPerMinute = 600, scope = scope, clock = { 0L })

    @Test
    fun `icons selection maps the addiction percentage`() = runTest {
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        val api = TornApiV2(
            keyProvider = { "secret-key" },
            governor = governor,
            scope = scope,
            client = mockClient(
                """
                {
                  "basic": { "name": "berlih" },
                  "icons": [
                    { "id": 61, "title": "Drug Addiction", "description": "Your battle stats in combat are slightly reduced (7%)" }
                  ]
                }
                """.trimIndent(),
            ),
        )
        assertEquals(7, api.getStatus().addictionPercent)
    }

    @Test
    fun `icons without an exact percentage keep the addiction null`() = runTest {
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        val api = TornApiV2(
            keyProvider = { "secret-key" },
            governor = governor,
            scope = scope,
            client = mockClient(
                """
                {
                  "basic": { "name": "berlih" },
                  "icons": [ { "id": 57, "title": "Drug addiction (1-4%)" } ]
                }
                """.trimIndent(),
            ),
        )
        assertNull(api.getStatus().addictionPercent)
    }

    @Test
    fun `decodes a combined v2 status payload`() = runTest {
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        try {
            val api = TornApiV2(
                keyProvider = { "secret-key" },
                governor = governor,
                scope = scope,
                client = mockClient(v2StatusJson),
            )
            val status = api.getStatus()
            assertEquals(1500918L, status.playerId)
            assertEquals("berlih", status.name)
            assertEquals(34, status.level)
            // rank comes from the v2 job position — `profile` has none.
            assertEquals("Major", status.rank)
            assertEquals("Traveling from Torn to UAE", status.status)
            assertEquals(400, status.energy)
            assertEquals(8, status.nerve)
            assertEquals(1575, status.health) // v2 `bars.life`
            assertEquals(5025, status.happy)
            assertEquals(4572930L, status.money) // v2 `money.wallet`
            assertEquals(903129L, status.points) // v2 `money.points`
            assertEquals(10, status.chain)
            // caps and regen come from the live API, not GameRules.
            assertEquals(150, status.maxEnergy)
            assertEquals(45, status.maxNerve)
            assertEquals(1575, status.maxHealth)
            assertEquals(5025, status.maxHappy)
            // Issue #92: the energy chunk interval is derived from donator
            // status, not from the bar's interval/increment. This payload has
            // no donator_status → free user (5 energy every 15 min = 900 s).
            assertEquals(900, status.energyRegenChunkSeconds)
            assertEquals(300, status.nerveSecondsPerPoint) // 300s / 1 pt
            assertEquals("Army", status.job?.name)
            assertEquals("Major", status.job?.position)
            assertEquals("UAE", status.travel?.destination)
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `energy recovery pace follows donator status`() = runTest {
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        try {
            // Issue #92: donators recover 5 energy per 10 min → a chunk every 600 s.
            assertEquals(600, energyPaceOf(statusJsonWithDonatorStatus("Donator"), scope, governor))
            // "Subscriber" is a donator tier too.
            assertEquals(600, energyPaceOf(statusJsonWithDonatorStatus("Subscriber"), scope, governor))
            // Free users (and payloads without the field) → 5 energy per 15 min.
            assertEquals(900, energyPaceOf(statusJsonWithDonatorStatus(null), scope, governor))
            assertEquals(900, energyPaceOf(statusJsonWithDonatorStatus(""), scope, governor))
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `decodes job points, work stats, cooldowns, education and battle stats`() = runTest {
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        try {
            val api = TornApiV2(
                keyProvider = { "secret-key" },
                governor = governor,
                scope = scope,
                client = mockClient(v2StatusJson),
            )
            val status = api.getStatus()

            // Job points are keyed by the lowercase job name ("Army" -> "army").
            assertEquals(0, status.job?.points)
            assertEquals(2485, status.job?.workStats?.endurance)
            assertEquals(2030, status.job?.workStats?.intelligence)
            assertEquals(4044, status.job?.workStats?.manualLabor)
            assertEquals(8559, status.job?.workStats?.total)

            // Cooldowns arrive as seconds remaining; they are stored as epoch seconds.
            val drugUntil = status.cooldowns?.drugUntil
            assertTrue(drugUntil != null && drugUntil > System.currentTimeMillis() / 1000L)
            assertNull(status.cooldowns?.medicalUntil) // 0 = ready
            assertNull(status.cooldowns?.boosterUntil)

            assertEquals(16, status.education?.courseId)
            assertEquals(1797314829L, status.education?.until)
            assertNull(status.education?.courseName) // resolved by the repository

            assertEquals(240081L, status.battleStats?.strength?.value)
            assertEquals(-20, status.battleStats?.strength?.modifier)
            assertEquals(233042L, status.battleStats?.dexterity?.value)
            assertEquals(5, status.battleStats?.dexterity?.modifier)
            assertEquals(920508L, status.battleStats?.total)

            // The soonest planned crime wins; completed crimes are ignored.
            assertEquals("Best of the Lot", status.organizedCrime?.name)
            assertEquals(4102440000L, status.organizedCrime?.readyAt)

            assertEquals(49319L, status.faction?.id)
            assertEquals("Reprisal", status.faction?.name)
            assertEquals("Cadre", status.faction?.position)
            assertNull(status.war) // filled by StatusRepository, not getStatus

            assertEquals(155716194L, status.bank?.amount)
            assertEquals(23686184L, status.bank?.profit)
            assertEquals(1802704359L, status.bank?.until)
            assertEquals(48.5, status.bank?.interestRate ?: 0.0, 0.0)

            assertEquals(1131L, status.hof?.attacks)
            assertEquals(39L, status.hof?.defends)
            assertEquals(92224L, status.hof?.battleStatsPosition)
            assertEquals(88989L, status.hof?.rankPosition)
            assertEquals(98844L, status.hof?.levelPosition)
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `decodes the active ranked war for our faction`() = runTest {
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        try {
            val api = TornApiV2(
                keyProvider = { "secret-key" },
                governor = governor,
                scope = scope,
                client = mockClient(rankedWarsJson),
            )
            val war = api.getRankedWar(factionId = 111)
            assertEquals("ODYSSEY", war?.opponentName)
            assertEquals("Tug of War", war?.mode)
            assertEquals(0L, war?.ourScore)
            assertEquals(0L, war?.theirScore)
            assertEquals(6800L, war?.target)
            assertEquals(4102444800L, war?.start)
            assertNull(war?.end) // still running / scheduled
            assertEquals(2L, war?.warId)
            assertEquals(222L, war?.opponentId)
            assertEquals(listOf("Day War"), war?.rules)
            assertEquals(0, war?.ourChain)
            assertEquals(0, war?.theirChain)
            assertNull(war?.winnerId)
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `decodes the merged own faction bundle into war detail`() = runTest {
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        val urls = mutableListOf<String>()
        try {
            val api = TornApiV2(
                keyProvider = { "secret-key" },
                governor = governor,
                scope = scope,
                client = mockClient(ownFactionBundleJson, urls),
            )
            val bundle = api.getFactionWarBundle(factionId = 111, own = true)

            assertEquals(111L, bundle.basic?.id)
            assertEquals("Crimson Blades", bundle.basic?.name)
            assertEquals("CB", bundle.basic?.tag)
            assertEquals(84, bundle.basic?.best_chain)
            assertEquals(2, bundle.members?.size)
            assertEquals(12, bundle.chain?.current)
            assertEquals(1.5, bundle.chain?.modifier ?: 0.0, 0.0)
            assertEquals(1, bundle.rankedwars?.size)

            // The merged multi-select is a single request.
            val url = urls.single().replace("%2C", ",")
            assertTrue(url.contains("selections=rankedwars,members,chain,basic"))
            assertTrue(url.contains("id=111"))

            val war = bundle.rankedwars!!.first().toWarInfo(111)
            assertEquals(5L, war?.warId)
            assertEquals(222L, war?.opponentId)
            assertEquals("Fallen Ones", war?.opponentName)
            assertEquals("Tug of War", war?.mode)
            assertEquals(listOf("Day War"), war?.rules)
            assertEquals(3420L, war?.ourScore)
            assertEquals(5100L, war?.theirScore)
            assertEquals(10000L, war?.target)
            assertEquals(12, war?.ourChain)
            assertEquals(31, war?.theirChain)

            val side = bundle.toWarSide(111)
            assertEquals("Gold", side.rank)
            assertEquals(12, side.memberCount)
            assertEquals(50, side.capacity)
            assertEquals(84, side.bestChain)
            assertEquals(900, side.daysOld)
            assertEquals(65, side.chain?.timeoutSeconds)

            val members = bundle.toWarMembers()
            assertEquals(2, members.size)
            val ghost = members.first()
            assertEquals("Ghost", ghost.name)
            assertEquals(42, ghost.level)
            assertEquals(214, ghost.daysInFaction)
            assertTrue(ghost.isRevivable)
            assertTrue(ghost.isOnWall)
            assertEquals("Online", ghost.lastActionStatus)
            assertEquals(1700000000L, ghost.lastActionAt)
            assertNull(ghost.statusUntil) // 0 means "no timer"
            assertEquals("Hospital", members[1].statusState)
            assertEquals(1700000450L, members[1].statusUntil)
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `decodes the enemy bundle without a ranked-wars selection`() = runTest {
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        val urls = mutableListOf<String>()
        try {
            val api = TornApiV2(
                keyProvider = { "secret-key" },
                governor = governor,
                scope = scope,
                client = mockClient(enemyFactionBundleJson, urls),
            )
            val bundle = api.getFactionWarBundle(factionId = 222, own = false)

            val url = urls.single().replace("%2C", ",")
            assertTrue(url.contains("selections=members,chain,basic"))
            assertTrue(url.contains("id=222"))
            assertNull(bundle.rankedwars)

            val side = bundle.toWarSide(222)
            assertEquals("Fallen Ones", side.name)
            assertEquals("FOE", side.tag)
            assertEquals(31, side.chain?.current)
            assertEquals(42, side.chain?.timeoutSeconds)

            val members = bundle.toWarMembers()
            assertEquals(1, members.size)
            assertEquals("Reaper", members.first().name)
            assertEquals(51, members.first().level)
            assertEquals(1700000080L, members.first().statusUntil)
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `decodes a player profile into a scout`() = runTest {
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        val urls = mutableListOf<String>()
        try {
            val api = TornApiV2(
                keyProvider = { "secret-key" },
                governor = governor,
                scope = scope,
                client = mockClient(playerProfileJson, urls),
            )
            val scout = api.getPlayerProfile(1L)

            assertEquals(1L, scout?.id)
            assertEquals("Ghost", scout?.name)
            assertEquals(42, scout?.level)
            assertEquals("Hitman", scout?.rank)
            assertEquals("The Ghost", scout?.title)
            assertEquals(1204, scout?.ageDays)
            assertEquals(111L, scout?.factionId)
            assertEquals("Okay", scout?.statusState)
            assertEquals("Online", scout?.lastActionStatus)
            assertEquals(true, scout?.revivable)
            assertEquals(37, scout?.awards)
            assertEquals(12, scout?.friends)
            assertEquals(4, scout?.enemies)
            assertEquals(100, scout?.lifeCurrent)
            assertEquals(100, scout?.lifeMax)
            assertTrue(urls.single().contains("user/1/profile"))
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `resolves education course names`() = runTest {
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        try {
            val api = TornApiV2(
                keyProvider = { "secret-key" },
                governor = governor,
                scope = scope,
                client = mockClient(educationCoursesJson),
            )
            val names = api.getEducationCourseNames()
            assertEquals("Ancient Japanese History", names[16])
            assertEquals("Introduction to History", names[14])
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `falls back to GameRules caps when bars are absent`() = runTest {
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        try {
            val api = TornApiV2(
                keyProvider = { "k" },
                governor = governor,
                scope = scope,
                client = mockClient("""{"profile": {"id": 1, "name": "Bob", "level": 3}}"""),
            )
            val status = api.getStatus()
            assertEquals(3, status.maxEnergy) // GameRules.maxEnergy(3)
            assertEquals(10, status.maxNerve) // GameRules.maxNerve
            assertNull(status.job)
            assertNull(status.travel)
            assertNull(status.cooldowns)
            assertNull(status.education)
            assertNull(status.battleStats)
            assertNull(status.organizedCrime)
            assertNull(status.faction)
            assertNull(status.war)
            assertNull(status.bank)
            assertNull(status.hof)
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `maps an API error body (code 2) to InvalidKeyException`() = runTest {
        val json = """{"error": {"code": 2, "error": "Incorrect key"}}"""
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        try {
            val api = TornApiV2(
                keyProvider = { "bad" },
                governor = governor,
                scope = scope,
                client = mockClient(json),
            )
            val result = runCatching { api.getStatus() }
            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is InvalidKeyException)
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `decodes the v2 events feed`() = runTest {
        val json = """
            {"events": [
              {"id": "ev-1", "timestamp": 1700000100, "event": "You attacked Bob"},
              {"id": "ev-2", "timestamp": 1700000000, "event": "You mugged Carol"}
            ]}
        """.trimIndent()
        val urls = mutableListOf<String>()
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        try {
            val api = TornApiV2(
                keyProvider = { "k" },
                governor = governor,
                scope = scope,
                client = mockClient(json, urls),
            )
            val events = api.getEvents()
            assertEquals(2, events.size)
            // v2 `events[].id` is stable — it becomes the domain id.
            assertEquals("ev-1", events.first().id)
            assertEquals("You attacked Bob", events.first().text)
            assertEquals(1700000100L, events.first().timestamp)
            assertNull(events.first().data) // v0 does not consume event data.
            // Plain-text events are requested, with an explicit limit.
            val url = urls.single()
            assertTrue(url.contains("striptags=true"))
            assertTrue(url.contains("limit="))
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `validateKey returns false when the API rejects the key`() = runTest {
        val json = """{"error": {"code": 2, "error": "Incorrect key"}}"""
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        try {
            val api = TornApiV2(
                keyProvider = { "bad" },
                governor = governor,
                scope = scope,
                client = mockClient(json),
            )
            assertEquals(false, api.validateKey())
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `validateKey propagates a network failure as NetworkException`() = runTest {
        // Contract callers (e.g. SessionViewModel) rely on: only an explicit
        // key rejection is a `false` — transport failures surface as
        // `NetworkException` so the caller can show a retry-able message
        // instead of treating the key as invalid.
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        try {
            val api = TornApiV2(
                keyProvider = { "k" },
                governor = governor,
                scope = scope,
                client = HttpClient(MockEngine) {
                    engine {
                        addHandler { throw java.io.IOException("no route to host") }
                    }
                },
            )
            val result = runCatching { api.validateKey() }
            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is NetworkException)
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `decodes torn stocks list from v2`() = runTest {
        val json = """
            {"stocks": [
              {"id": 1, "name": "Torn & Co", "acronym": "TNC",
               "images": {"logo": "https://img/logo.svg"},
               "market": {"price": 1157.48, "cap": 32800000000000, "shares": 1000000, "investors": 31800},
               "bonus": {"passive": true, "frequency": 7, "requirement": 1500000, "description": "Weekly"}}
            ]}
        """.trimIndent()
        val urls = mutableListOf<String>()
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        try {
            val api = TornApiV2(
                keyProvider = { "k" },
                governor = governor,
                scope = scope,
                client = mockClient(json, urls),
            )
            val stocks = api.getStocks()
            assertEquals(1, stocks.size)
            assertEquals(1, stocks.single().id)
            assertEquals("TNC", stocks.single().acronym)
            assertEquals(1157.48, stocks.single().price, 0.0001)
            assertEquals("https://img/logo.svg", stocks.single().logoUrl)
            val url = urls.single()
            assertTrue(url.contains("/v2/torn/stocks"))
            assertTrue(!url.contains("cat="))
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `stock detail sends cat range and maps performances`() = runTest {
        val json = """
            {"stocks": {
              "id": 1, "name": "Torn & Co", "acronym": "TNC",
              "market": {"price": 100.0, "cap": 1000, "shares": 10, "investors": 2},
              "chart": {
                "performance": {
                  "last_week": {"change": 5.0, "change_percentage": 5.0, "start": 95.0, "end": 100.0, "high": 101.0, "low": 94.0}
                },
                "history": [
                  {"timestamp": 200, "price": 100.0},
                  {"timestamp": 100, "price": 95.0}
                ]
              }
            }}
        """.trimIndent()
        val urls = mutableListOf<String>()
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        try {
            val api = TornApiV2(
                keyProvider = { "k" },
                governor = governor,
                scope = scope,
                client = mockClient(json, urls),
            )
            val detail = api.getStockDetail(1, com.torn.efficient.core.model.StockRange.WEEK)
            assertEquals(1, detail.stock.id)
            assertEquals(5.0, detail.performance(com.torn.efficient.core.model.StockRange.WEEK)!!.change, 0.0)
            assertEquals(listOf(95.0, 100.0), detail.history.map { it.price })
            val url = urls.single()
            assertTrue(url.contains("/v2/torn/1/stocks"))
            assertTrue(url.contains("cat=week"))
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `user stocks decodes holdings and preserves error 16`() = runTest {
        val json = """
            {"stocks": [
              {"id": 1, "shares": 100,
               "bonus": {"available": true, "increment": 5, "progress": 10, "frequency": 10},
               "transactions": [{"id": 9, "shares": 100, "price": 90.0, "timestamp": 1700000000}]}
            ]}
        """.trimIndent()
        val urls = mutableListOf<String>()
        val scope = backgroundScope
        val governor = newGovernor(scope)
        governor.start()
        try {
            val api = TornApiV2(
                keyProvider = { "k" },
                governor = governor,
                scope = scope,
                client = mockClient(json, urls),
            )
            val holdings = api.getUserStocks()
            assertEquals(1, holdings.size)
            assertEquals(100L, holdings.single().shares)
            assertEquals(1, holdings.single().transactions.size)
            assertTrue(holdings.single().bonus!!.available)
            val url = urls.single()
            assertTrue(url.contains("/v2/user/stocks"))
        } finally {
            governor.stop()
        }

        val scope2 = backgroundScope
        val governor2 = newGovernor(scope2)
        governor2.start()
        try {
            val api = TornApiV2(
                keyProvider = { "k" },
                governor = governor2,
                scope = scope2,
                client = mockClient("""{"error":{"code":16,"error":"Access level of this key is not high enough"}}"""),
            )
            val result = runCatching { api.getUserStocks() }
            assertTrue(result.exceptionOrNull() is AccessLevelException)
        } finally {
            governor2.stop()
        }
    }

    @Test
    fun `throws InvalidKeyException when no key is configured`() = runTest {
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
            val result = runCatching { api.getStatus() }
            assertTrue(result.exceptionOrNull() is InvalidKeyException)
        } finally {
            governor.stop()
        }
    }
}
