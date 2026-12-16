package com.torn.efficient.feature.session

import com.torn.efficient.core.model.FfScouterKeyStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FfScouterStatusLineTest {

    private val nowMs = 1_765_900_000_000L // fixed instant, ms since epoch

    private fun line(
        hasKey: Boolean = true,
        status: FfScouterKeyStatus? = null,
        error: String? = null,
        checkedAtMs: Long = 0,
    ): String = ffScouterStatusLine(hasKey, status, error, checkedAtMs, nowMs)

    @Test
    fun `no key stored`() {
        assertEquals("No FFScouter key stored yet.", line(hasKey = false))
    }

    @Test
    fun `key stored but never checked`() {
        assertEquals("Not checked yet.", line())
    }

    @Test
    fun `key not registered with ffscouter`() {
        val status = FfScouterKeyStatus(registered = false, premium = false, premiumExpiresAt = null, policyUpdateRequired = false)
        assertEquals("Not registered with FFScouter yet.", line(status = status))
    }

    @Test
    fun `registered free key`() {
        val status = FfScouterKeyStatus(registered = true, premium = false, premiumExpiresAt = null, policyUpdateRequired = false)
        assertEquals("Registered · Free", line(status = status))
    }

    @Test
    fun `registered premium key shows the expiry`() {
        val status = FfScouterKeyStatus(registered = true, premium = true, premiumExpiresAt = nowMs / 1000 + 86_400, policyUpdateRequired = false)
        assertTrue(line(status = status).startsWith("Registered · Premium until "))
    }

    @Test
    fun `registered premium key without expiry`() {
        val status = FfScouterKeyStatus(registered = true, premium = true, premiumExpiresAt = null, policyUpdateRequired = false)
        assertEquals("Registered · Premium", line(status = status))
    }

    @Test
    fun `error wins over the status and carries no timestamp`() {
        val status = FfScouterKeyStatus(registered = true, premium = false, premiumExpiresAt = null, policyUpdateRequired = false)
        assertEquals(
            "FFScouter is rate limiting requests. Estimates resume shortly.",
            line(status = status, error = "FFScouter is rate limiting requests. Estimates resume shortly.", checkedAtMs = nowMs - 60_000),
        )
    }

    @Test
    fun `checked timestamp is appended to successful states`() {
        val status = FfScouterKeyStatus(registered = true, premium = false, premiumExpiresAt = null, policyUpdateRequired = false)
        assertEquals("Registered · Free · checked 1m ago", line(status = status, checkedAtMs = nowMs - 60_000))
    }
}