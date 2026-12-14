package com.torn.efficient.ui.browser

import java.net.URI

/**
 * Recognises a sign-in hand-off in progress.
 *
 * Google's "tap yes" 2FA prompt, an authenticator app or a password manager
 * takes the player out of torn-efficient for a moment. That stops (and would
 * otherwise destroy) the in-app browser while the OAuth popup is mid-flow,
 * losing the login. This pure-Kotlin classifier lets [BrowserSession] keep
 * that page alive across the app switch.
 *
 * It only classifies URLs — it never reads page content or cookies.
 */
object AuthFlow {

    /** Hosts Torn's login modal can hand off to (Google/Apple OAuth). */
    private val PROVIDER_HOSTS = setOf(
        "accounts.google.com",
        "accounts.youtube.com",
        "appleid.apple.com",
        "idmsa.apple.com",
    )

    /**
     * True when [url] is an OAuth provider page or a Torn login page. Blank,
     * unparseable and lookalike hosts are not auth pages.
     */
    fun isAuthUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = try {
            URI(url)
        } catch (_: Exception) {
            return false
        }
        val host = uri.host?.lowercase() ?: return false
        if (host in PROVIDER_HOSTS) return true
        if (!isTornHost(host)) return false

        val path = uri.path.orEmpty().lowercase()
        val query = uri.query.orEmpty().lowercase()
        return path.startsWith("/login") ||
            query.split('&').any { it == "sid=auth" }
    }

    private fun isTornHost(host: String): Boolean =
        host == "torn.com" || host == TornUrls.HOST || host.endsWith(".torn.com")
}
