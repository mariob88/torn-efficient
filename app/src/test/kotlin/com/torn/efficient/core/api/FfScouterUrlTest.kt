package com.torn.efficient.core.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SEC-01 for the second host: FFScouter authenticates with the same key in the
 * query string, so URL construction and redaction must be covered exactly as
 * they are for Torn.
 */
class FfScouterUrlTest {

    private val key = "ABCDEFGH12345678"

    @Test
    fun `build appends parameters and the key`() {
        val url = FfScouterUrl.build(
            path = "api/v1/get-stats",
            parameters = mapOf("targets" to "1,2"),
            key = key,
        )

        assertEquals(
            "https://ffscouter.com/api/v1/get-stats?targets=1%2C2&key=$key",
            url,
        )
    }

    @Test
    fun `build works without parameters`() {
        val url = FfScouterUrl.build(path = "api/v1/check-key", parameters = emptyMap(), key = key)

        assertEquals("https://ffscouter.com/api/v1/check-key?key=$key", url)
    }

    @Test
    fun `redact removes the key value`() {
        val url = FfScouterUrl.build("api/v1/check-key", emptyMap(), key)

        val redacted = FfScouterUrl.redact(url)

        assertTrue(redacted.contains(FfScouterUrl.REDACTED_KEY))
        assertTrue(!redacted.contains(key))
    }

    @Test
    fun `redactCause scrubs an embedded FFScouter URL`() {
        val raw = RuntimeException(
            "Request timeout [url=https://ffscouter.com/api/v1/get-stats?targets=1&key=$key]",
        )

        val safe = FfScouterUrl.redactCause(raw)

        assertTrue(safe.message!!.contains(FfScouterUrl.REDACTED_KEY))
        assertTrue(!safe.message!!.contains(key))
    }

    @Test
    fun `redactCause leaves unrelated messages untouched`() {
        val raw = RuntimeException("offline")

        assertEquals(raw, FfScouterUrl.redactCause(raw))
    }
}
