package com.torn.efficient.core.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.serialization.kotlinx.json.json
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SEC-01 regression tests: the API key must never appear in a request URL
 * that is logged, or in the message/cause/suppressed of a thrown exception.
 */
class TornUrlTest {

    // --- build ---

    @Test
    fun `build appends key last and encodes values`() {
        val url = TornUrl.build(
            path = "user",
            parameters = mapOf(
                "selections" to "basic,bars",
                "comment" to "torn-efficient",
            ),
            key = "abc123",
        )
        assertTrue(url.startsWith("https://api.torn.com/v2/user?"))
        // The key is the final parameter and is present verbatim (16-char keys
        // are URL-safe, but the builder must not mangle them).
        assertTrue(url.endsWith("&key=abc123"))
        // Comma in a selection is percent-encoded.
        assertTrue(url.contains("selections=basic%2Cbars"))
    }

    @Test
    fun `build encodes special characters in values`() {
        val url = TornUrl.build(
            path = "forum/1/thread",
            parameters = mapOf("stripTags" to "true", "note" to "a b&c=d"),
            key = "k",
        )
        // URLEncoder encodes spaces as '+'.
        assertTrue(url.contains("note=a+b%26c%3Dd"))
        assertTrue(url.contains("stripTags=true"))
    }

    // --- redact ---

    @Test
    fun `redact removes the key parameter entirely`() {
        val url = "https://api.torn.com/v2/user?selections=basic&key=secret123&x=1"
        val redacted = TornUrl.redact(url)
        assertFalse("raw key must not survive", redacted.contains("secret123"))
        assertFalse("literal key= must not survive", redacted.contains("key="))
        assertTrue("redaction marker expected", redacted.contains(TornUrl.REDACTED_KEY))
        // Other parameters are untouched.
        assertTrue(redacted.contains("selections=basic"))
        assertTrue(redacted.contains("x=1"))
    }

    @Test
    fun `redact leaves a URL without a key unchanged`() {
        val url = "https://api.torn.com/v2/user?selections=basic"
        assertEquals(url, TornUrl.redact(url))
    }

    // --- redactCause ---

    @Test
    fun `redactCause strips the URL from a timeout message`() {
        val raw = HttpRequestTimeoutException(
            url = "https://api.torn.com/v2/user?selections=basic&key=secret123",
            timeoutMillis = 20_000L,
        )
        val redacted = TornUrl.redactCause(raw)
        val msg = redacted.message.orEmpty()
        assertFalse("raw key must not survive in the cause", msg.contains("secret123"))
        assertFalse("literal key= must not survive in the cause", msg.contains("key="))
        assertTrue("redaction marker expected", msg.contains(TornUrl.REDACTED_KEY))
    }

    @Test
    fun `redactCause returns the throwable unchanged when there is no Torn URL`() {
        val raw = RuntimeException("boom")
        val result = TornUrl.redactCause(raw)
        assertTrue(result === raw)
    }

    // --- Full client regression (SEC-01 step 3) ---

    /**
     * A timeout through the real request path must not leak the key anywhere
     * in the exception chain (message, cause, suppressed). The engine throws
     * the same exception Ktor's request-timeout plugin produces: a message
     * embedding the full request URL.
     */
    @Test
    fun `timeout through TornApiV2 never exposes the key in the exception chain`() = runTest {
        val client = timeoutClient()
        val scope = backgroundScope
        val governor = RateGovernor(callsPerMinute = 600, scope = scope, clock = { 0L })
        governor.start()
        try {
            val api = TornApiV2(
                keyProvider = { "super-secret-key" },
                governor = governor,
                scope = scope,
                client = client,
            )
            val result = runCatching { api.getStatus() }
            assertTrue("expected a failure", result.isFailure)
            val ex = result.exceptionOrNull()!!
            assertTrue(ex is NetworkException)
            assertKeyNotInChain(ex)
            // The chain must contain the redacted cause (the coroutine machinery may
            // add an extra wrapper, so walk the chain to find it).
            assertTrue("redaction marker expected somewhere in cause chain",
                ex.hasCauseWithMessage(TornUrl.REDACTED_KEY))
        } finally {
            governor.stop()
        }
    }

    /** Same guarantee for the forum request path (TornRequester). */
    @Test
    fun `timeout through TornRequester never exposes the key in the exception chain`() = runTest {
        val requester = TornRequester({ "super-secret-key" }, timeoutClient())
        val result = runCatching {
            requester.request("forum/categories", mapOf("comment" to "torn-efficient"))
        }
        assertTrue("expected a failure", result.isFailure)
        val ex = result.exceptionOrNull()!!
        assertTrue(ex is NetworkException)
        assertKeyNotInChain(ex)
        assertTrue("redaction marker expected somewhere in cause chain",
            ex.hasCauseWithMessage(TornUrl.REDACTED_KEY))
    }

    /**
     * A transport error that does not embed a URL is still wrapped, and the
     * original cause is preserved (it holds no secret).
     */
    @Test
    fun `plain IOException cause is preserved without a URL`() = runTest {
        val client = HttpClient(MockEngine) {
            engine { addHandler { throw java.io.IOException("no route to host") } }
        }
        val requester = TornRequester({ "super-secret-key" }, client)
        val result = runCatching { requester.request("forum/categories") }
        assertTrue("expected a failure", result.isFailure)
        val ex = result.exceptionOrNull()!!
        assertTrue(ex is NetworkException)
        assertKeyNotInChain(ex)
        assertEquals("no route to host", ex.cause?.message)
    }

    /**
     * MockEngine whose handler throws the exception Ktor's request-timeout
     * plugin produces — a message embedding the full request URL, key included.
     */
    private fun timeoutClient(): HttpClient = HttpClient(MockEngine) {
        install(ContentNegotiation) { json(TornJson) }
        expectSuccess = false
        engine {
            addHandler { req ->
                throw HttpRequestTimeoutException(req.url.toString(), 20_000L)
            }
        }
    }

    /** Walks message, cause and suppressed of the whole chain. */
    private fun assertKeyNotInChain(t: Throwable) {
        val seen = mutableSetOf<Throwable>()
        fun check(x: Throwable) {
            if (!seen.add(x)) return
            val msg = x.message.orEmpty()
            assertFalse("key leaked in message: $msg", msg.contains("super-secret-key"))
            assertFalse("key= leaked in message: $msg", msg.contains("key="))
            x.cause?.let(::check)
            x.suppressed.forEach(::check)
        }
        check(t)
    }

    private fun Throwable.hasCauseWithMessage(substring: String): Boolean {
        var current: Throwable? = this
        while (current != null) {
            if (current.message?.contains(substring) == true) return true
            current = current.cause
        }
        return false
    }
}
