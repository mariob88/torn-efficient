package com.torn.efficient.core.api

import com.torn.efficient.core.model.EstimateSource
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locks down the FFScouter client contract.
 *
 * Fixtures are live captures from `https://ffscouter.com/api/v1` (spec v1.26.0,
 * 2026-12-15) with player ids replaced by placeholders; the key is a fake.
 */
class FfScouterApiV1Test {

    private val fakeKey = "TESTKEY000000001"

    private fun mockClient(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
        urlCaptor: MutableList<String>? = null,
    ) = HttpClient(MockEngine) {
        expectSuccess = false
        engine {
            addHandler { req ->
                urlCaptor?.add(req.url.toString())
                respond(
                    content = body,
                    status = status,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        }
    }

    private fun api(client: HttpClient, key: String? = fakeKey) =
        FfScouterApiV1(keyProvider = { key }, client = client)

    /** Shape of a real `get-stats` response: two covered players, one gap. */
    private val statsJson = """
        [
          {"player_id":101,"fair_fight":155.83,"bs_estimate":3755552899,
           "bs_estimate_human":"3.76b","bss_public":120185,"last_updated":1797169072,
           "source":"bss","distribution":null,
           "available_estimates":{"bss":{},"premium":null,"spies":null},
           "premium_insights_available":true},
          {"player_id":102,"fair_fight":null,"bs_estimate":null,"bs_estimate_human":null,
           "bss_public":null,"last_updated":null,"source":"bss","distribution":null,
           "available_estimates":{"bss":null,"premium":null,"spies":null},
           "premium_insights_available":false}
        ]
    """.trimIndent()

    @Test
    fun `stats decodes covered and uncovered players`() = runTest {
        val result = api(mockClient(statsJson)).stats(listOf(101, 102))

        val covered = result.getValue(101)
        assertEquals(155.83, covered.fairFight!!, 0.001)
        assertEquals("3.76b", covered.bsEstimateHuman)
        assertEquals(3_755_552_899L, covered.bsEstimate)
        assertEquals(EstimateSource.BSS, covered.source)
        assertEquals(1_797_169_072L, covered.updatedAt)
        assertNull("free keys have no distribution", covered.distributionHuman)
        assertTrue(!covered.isBlank)

        val gap = result.getValue(102)
        assertTrue("a player without numbers is blank", gap.isBlank)
        assertEquals(EstimateSource.BSS, gap.source)
    }

    @Test
    fun `stats decodes the premium distribution when present`() = runTest {
        val body = """
            [{"player_id":103,"fair_fight":9.1,"bs_estimate":100,"bs_estimate_human":"100m",
              "bss_public":10,"last_updated":1797169072,"source":"premium",
              "distribution":{"last_updated":1797169072,
                              "distribution_human":"STR (60%) SPD (30%)",
                              "stats_percentage":{"strength":60,"speed":30,
                                                  "defense":5,"dexterity":5}},
              "premium_insights_available":true}]
        """.trimIndent()

        val estimate = api(mockClient(body)).stats(listOf(103)).getValue(103)

        assertEquals(EstimateSource.PREMIUM, estimate.source)
        assertEquals("STR (60%) SPD (30%)", estimate.distributionHuman)
    }

    @Test
    fun `stats sends every id in one batched request`() = runTest {
        val urls = mutableListOf<String>()
        api(mockClient("[]", urlCaptor = urls)).stats(listOf(1, 2, 3))

        assertEquals(1, urls.size)
        val url = urls.single()
        assertTrue(url.startsWith("https://ffscouter.com/api/v1/get-stats?"))
        assertTrue("comma-encoded targets list", url.contains("targets=1%2C2%2C3"))
        assertTrue("key travels as a query parameter", url.contains("key=$fakeKey"))
    }

    @Test
    fun `an empty id list makes no request`() = runTest {
        val urls = mutableListOf<String>()
        val result = api(mockClient("[]", urlCaptor = urls)).stats(emptyList())

        assertTrue(result.isEmpty())
        assertTrue(urls.isEmpty())
    }

    @Test
    fun `unregistered key maps to KeyNotRegisteredException`() {
        val body = """{"code":6,"error":"Invalid API key. Please sign up at ffscouter.com to use this service"}"""
        val client = mockClient(body, HttpStatusCode.Unauthorized)

        assertThrows(KeyNotRegisteredException::class.java) {
            runTest { api(client).stats(listOf(1)) }
        }
    }

    @Test
    fun `target validation error keeps its code`() {
        val body = """{"code":3,"error":"The targets parameter is required"}"""
        val client = mockClient(body, HttpStatusCode.BadRequest)

        val e = assertThrows(ApiResponseException::class.java) {
            runTest { api(client).stats(listOf(1)) }
        }
        assertEquals(3, e.code)
    }

    @Test
    fun `rate limit carries retry_after_seconds`() {
        val body = """{"code":21,"error":"Rate limit exceeded. Please retry shortly.","retry_after_seconds":12}"""
        val client = mockClient(body, HttpStatusCode.TooManyRequests)

        val e = assertThrows(RateLimitException::class.java) {
            runTest { api(client).stats(listOf(1)) }
        }
        assertEquals(12, e.retryAfterSeconds)
    }

    @Test
    fun `a banned faction is surfaced with its code`() {
        val body = """{"code":4011,"error":"Your faction is banned from FFScouter."}"""
        val client = mockClient(body, HttpStatusCode.Forbidden)

        val e = assertThrows(ApiResponseException::class.java) {
            runTest { api(client).stats(listOf(1)) }
        }
        assertEquals(4011, e.code)
    }

    @Test
    fun `check key decodes registration and premium state`() = runTest {
        val body = """
            {"key":"TESTKEY000000001","is_registered":true,"registered_at":1783171877,
             "policy_version":2,"policy_update_required":false,"is_premium":false,
             "premium_expires_at":null,"faction_id":49319}
        """.trimIndent()

        val status = api(mockClient(body)).checkKey()

        assertTrue(status.registered)
        assertTrue(!status.premium)
        assertNull(status.premiumExpiresAt)
        assertTrue(!status.policyUpdateRequired)
    }

    @Test
    fun `a key that is not registered decodes as such without throwing`() = runTest {
        val body = """{"key":"TESTKEY000000001","is_registered":false,"is_premium":false}"""

        val status = api(mockClient(body)).checkKey()

        assertTrue(!status.registered)
    }

    @Test
    fun `no stored key fails before any request`() {
        val urls = mutableListOf<String>()
        val client = mockClient(statsJson, urlCaptor = urls)

        assertThrows(InvalidKeyException::class.java) {
            runTest { api(client, key = null).stats(listOf(1)) }
        }
        assertTrue(urls.isEmpty())
    }

    @Test
    fun `transport failures never leak the key`() {
        val client = HttpClient(MockEngine) {
            expectSuccess = false
            engine {
                addHandler {
                    throw IOException("timeout for https://ffscouter.com/api/v1/get-stats?key=$fakeKey")
                }
            }
        }

        val e = assertThrows(NetworkException::class.java) {
            runTest { api(client).stats(listOf(1)) }
        }
        val messages = generateSequence<Throwable>(e) { it.cause }
            .mapNotNull { it.message }
            .joinToString(" | ")
        assertTrue("the key must never appear: $messages", !messages.contains(fakeKey))
    }
}
