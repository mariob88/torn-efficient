package com.torn.efficient.core.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SEC-16: the centralized Torn error-code mapping.
 *
 * Covers every code in Torn's published list plus the edge cases the parser
 * must pass through silently.
 */
class TornApiErrorsTest {

    private fun body(code: Int, message: String? = null): String =
        if (message == null) {
            """{"error": {"code": $code}}"""
        } else {
            """{"error": {"code": $code, "error": "$message"}}"""
        }

    private fun thrown(code: Int, message: String? = null): Throwable =
        runCatching { TornApiErrors.throwIfApiError(body(code, message)) }.exceptionOrNull()
            ?: error("Expected an exception for code $code")

    // --- Published codes (https://www.torn.com/api.html#errorcodes) ---

    @Test
    fun `code 2 (incorrect key) maps to InvalidKeyException`() {
        val e = thrown(2, "Incorrect key")
        assertTrue(e is InvalidKeyException)
        assertEquals("Incorrect key", e.message)
    }

    @Test
    fun `code 5 (too many requests) maps to RateLimitException`() {
        val e = thrown(5, "Too many requests")
        assertTrue(e is RateLimitException)
    }

    @Test
    fun `code 7 (incorrect ID-entity relation) maps to AccessLevelException`() {
        val e = thrown(7, "Incorrect ID-entity relation")
        assertTrue(e is AccessLevelException)
    }

    @Test
    fun `code 9 (API disabled) maps to ApiResponseException, not DailyLimitException`() {
        val e = thrown(9, "API disabled")
        assertTrue(e is ApiResponseException)
        assertEquals(9, (e as ApiResponseException).code)
    }

    @Test
    fun `code 10 (key owner in federal jail) maps to ApiResponseException`() {
        val e = thrown(10, "Key owner is in federal jail")
        assertTrue(e is ApiResponseException)
        assertEquals(10, (e as ApiResponseException).code)
    }

    @Test
    fun `code 11 (key change error) maps to ApiResponseException`() {
        val e = thrown(11, "Key change error")
        assertTrue(e is ApiResponseException)
        assertEquals(11, (e as ApiResponseException).code)
    }

    @Test
    fun `code 14 (daily read limit) maps to DailyLimitException`() {
        val e = thrown(14, "Daily read limit reached")
        assertTrue(e is DailyLimitException)
    }

    @Test
    fun `code 16 (access level) maps to AccessLevelException`() {
        val e = thrown(16, "Access level of this key is not high enough")
        assertTrue(e is AccessLevelException)
    }

    // --- Edge cases ---

    @Test
    fun `unknown code maps to ApiResponseException carrying the code`() {
        val e = thrown(999, "Unknown error")
        assertTrue(e is ApiResponseException)
        assertEquals(999, (e as ApiResponseException).code)
    }

    @Test
    fun `missing message falls back to a generic message with the code`() {
        val e = thrown(14)
        assertTrue(e is DailyLimitException)
        assertEquals("API error 14", e.message)
    }

    @Test
    fun `code 0 passes through silently`() {
        // No exception expected.
        TornApiErrors.throwIfApiError(body(0, "ok"))
    }

    @Test
    fun `non-error JSON passes through silently`() {
        TornApiErrors.throwIfApiError("""{"user": {"basic": {}}}""")
    }

    @Test
    fun `non-JSON body passes through silently`() {
        TornApiErrors.throwIfApiError("plain text")
    }

    @Test
    fun `empty body passes through silently`() {
        TornApiErrors.throwIfApiError("")
    }

    @Test
    fun `malformed error JSON passes through silently`() {
        TornApiErrors.throwIfApiError("""{"error": "not-an-object"}""")
    }

    @Test
    fun `error envelope without a code passes through silently`() {
        TornApiErrors.throwIfApiError("""{"error": {"error": "no code"}}""")
    }
}
