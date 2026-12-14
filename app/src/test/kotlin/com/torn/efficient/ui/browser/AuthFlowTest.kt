package com.torn.efficient.ui.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthFlowTest {

    @Test
    fun `oauth provider pages count as auth`() {
        assertTrue(AuthFlow.isAuthUrl("https://accounts.google.com/o/oauth2/v2/auth?x=1"))
        assertTrue(AuthFlow.isAuthUrl("https://accounts.google.com/signin/v2/challenge"))
        assertTrue(AuthFlow.isAuthUrl("https://accounts.youtube.com/accounts/SetSID"))
        assertTrue(AuthFlow.isAuthUrl("https://appleid.apple.com/auth/authorize"))
        assertTrue(AuthFlow.isAuthUrl("https://idmsa.apple.com/appleauth/auth"))
    }

    @Test
    fun `torn login pages count as auth`() {
        assertTrue(AuthFlow.isAuthUrl("https://www.torn.com/login.php"))
        assertTrue(AuthFlow.isAuthUrl("https://www.torn.com/page.php?sid=Auth"))
        assertTrue(AuthFlow.isAuthUrl("https://www.torn.com/page.php?step=1&sid=Auth"))
        assertTrue(AuthFlow.isAuthUrl("https://torn.com/login.php"))
    }

    @Test
    fun `regular torn pages are not auth`() {
        assertFalse(AuthFlow.isAuthUrl("https://www.torn.com/index.php"))
        assertFalse(AuthFlow.isAuthUrl("https://www.torn.com/gym.php"))
        assertFalse(AuthFlow.isAuthUrl("https://www.torn.com/page.php?sid=travel"))
        assertFalse(AuthFlow.isAuthUrl("https://www.torn.com/page.php?sid=ItemMarket"))
    }

    @Test
    fun `non-http and malformed urls are not auth`() {
        assertFalse(AuthFlow.isAuthUrl(null))
        assertFalse(AuthFlow.isAuthUrl(""))
        assertFalse(AuthFlow.isAuthUrl("about:blank"))
        assertFalse(AuthFlow.isAuthUrl("not a url"))
        assertFalse(AuthFlow.isAuthUrl("javascript:alert(1)"))
    }

    @Test
    fun `lookalike hosts are not auth`() {
        assertFalse(AuthFlow.isAuthUrl("https://evilaccounts.google.com/login"))
        assertFalse(AuthFlow.isAuthUrl("https://accounts.google.com.evil.com/login"))
        assertFalse(AuthFlow.isAuthUrl("https://torn.com.evil.com/login.php"))
        assertFalse(AuthFlow.isAuthUrl("https://not-torn.com/login.php"))
    }
}
