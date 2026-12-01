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

    private fun mockClient(body: String) = HttpClient(MockEngine) {
        install(ContentNegotiation) { json(TornJson) }
        expectSuccess = false
        engine {
            addHandler { _ ->
                respond(
                    content = body,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        }
    }

    /**
     * A real (redacted) v2 `user` response for `selections=basic,bars,travel,job,money`
     * — same shapes as live captures from the API.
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
          "money": {"points": 903129, "wallet": 4572930, "city_bank": {"amount": 155716194}}
        }
    """.trimIndent()

    @Test
    fun `decodes a combined v2 status payload`() = runTest {
        val scope = backgroundScope
        val governor = RateGovernor(callsPerMinute = 600, scope = scope, clock = { 0L })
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
            assertEquals(10, status.chain)
            // caps and regen come from the live API, not GameRules.
            assertEquals(150, status.maxEnergy)
            assertEquals(45, status.maxNerve)
            assertEquals(1575, status.maxHealth)
            assertEquals(5025, status.maxHappy)
            assertEquals(120, status.energySecondsPerPoint) // 600s / 5 pts
            assertEquals(300, status.nerveSecondsPerPoint) // 300s / 1 pt
            assertEquals("Army", status.job?.name)
            assertEquals("Major", status.job?.position)
            assertEquals("UAE", status.travel?.destination)
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `falls back to GameRules caps when bars are absent`() = runTest {
        val scope = backgroundScope
        val governor = RateGovernor(callsPerMinute = 600, scope = scope, clock = { 0L })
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
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `maps an API error body (code 2) to InvalidKeyException`() = runTest {
        val json = """{"error": {"code": 2, "error": "Incorrect key"}}"""
        val scope = backgroundScope
        val governor = RateGovernor(callsPerMinute = 600, scope = scope, clock = { 0L })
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
        val scope = backgroundScope
        val governor = RateGovernor(callsPerMinute = 600, scope = scope, clock = { 0L })
        governor.start()
        try {
            val api = TornApiV2(
                keyProvider = { "k" },
                governor = governor,
                scope = scope,
                client = mockClient(json),
            )
            val events = api.getEvents()
            assertEquals(2, events.size)
            // v2 `events[].id` is stable — it becomes the domain id.
            assertEquals("ev-1", events.first().id)
            assertEquals("You attacked Bob", events.first().text)
            assertEquals(1700000100L, events.first().timestamp)
            assertNull(events.first().data) // v0 does not consume event data.
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `throws InvalidKeyException when no key is configured`() = runTest {
        val scope = backgroundScope
        val governor = RateGovernor(callsPerMinute = 600, scope = scope, clock = { 0L })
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
