package com.torn.efficient.ui.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 5xx card decision: a page that finished and rendered is not an error.
 * Torn answers some profile requests with a 503 status but the full real
 * page as the body, and touch/scroll-triggered background fetches can be
 * classified as main-frame — neither may card over a working page.
 */
class HttpErrorDecisionTest {

    private val profile = "https://www.torn.com/profiles.php?XID=3171486"
    private val hallOfFame = "https://www.torn.com/page.php?sid=hof"

    @Test
    fun `no pending error never cards`() {
        assertFalse(shouldShowHttpCard(null, profile, ""))
        assertFalse(shouldShowHttpCard(null, profile, "Arktrickster's Profile | Torn"))
    }

    @Test
    fun `error for a different url than the finished page is dropped`() {
        // Background profile fetch 503'd while the Hall of Fame page is up.
        assertFalse(shouldShowHttpCard(profile, hallOfFame, "Hall of Fame | TORN"))
        assertFalse(shouldShowHttpCard(profile, hallOfFame, ""))
    }

    @Test
    fun `soft 503 document that rendered does not card`() {
        // The 503 was the document, but the real page (and title) arrived.
        assertFalse(shouldShowHttpCard(profile, profile, "Arktrickster's Profile | Torn"))
    }

    @Test
    fun `503 document with nothing rendered cards`() {
        assertTrue(shouldShowHttpCard(profile, profile, ""))
        assertTrue(shouldShowHttpCard(profile, profile, "   "))
    }

    @Test
    fun `unknown finished url drops the pending error`() {
        assertFalse(shouldShowHttpCard(profile, null, ""))
    }
}
