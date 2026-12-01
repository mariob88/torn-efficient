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
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class TornApiV1Test {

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

    @Test
    fun `decodes a combined status payload`() = runTest {
        val json = """
            {
              "basic": {"player_id": 42, "name": "Alice", "level": 5, "rank": "Cadet", "status": "OK"},
              "bars": {"happy": 80, "energy": 3, "nerve": 2, "health": 100, "chain": 0, "money": 12345},
              "job": {"job": 1, "job_name": "Courier", "job_last_updated": 1700000000, "job_remaining": 60},
              "travel": {"destination": "San Andreas", "departed": 1699999000, "arrived": 1700001000}
            }
        """.trimIndent()
        val scope = backgroundScope
        val governor = RateGovernor(callsPerMinute = 600, scope = scope, clock = { 0L })
        governor.start()
        try {
            val api = TornApiV1(
                keyProvider = { "secret-key" },
                governor = governor,
                scope = scope,
                client = mockClient(json),
            )
            val status = api.getStatus()
            assertEquals(42L, status.playerId)
            assertEquals("Alice", status.name)
            assertEquals(5, status.level)
            assertEquals(3, status.energy)
            assertEquals(12345L, status.money)
            assertEquals("Courier", status.job?.name)
            assertEquals("San Andreas", status.travel?.destination)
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
            val api = TornApiV1(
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
    fun `decodes the events feed`() = runTest {
        val json = """
            {"events": [
              {"event": "You attacked Bob", "timestamp": 1700000100, "data": "x"},
              {"event": "You mugged Carol", "timestamp": 1700000000}
            ]}
        """.trimIndent()
        val scope = backgroundScope
        val governor = RateGovernor(callsPerMinute = 600, scope = scope, clock = { 0L })
        governor.start()
        try {
            val api = TornApiV1(
                keyProvider = { "k" },
                governor = governor,
                scope = scope,
                client = mockClient(json),
            )
            val events = api.getEvents()
            assertEquals(2, events.size)
            assertEquals("You attacked Bob", events.first().text)
            assertEquals(1700000100L, events.first().timestamp)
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
            val api = TornApiV1(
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