package com.torn.efficient.core.api

/**
 * Centralized URL construction for the FFScouter API (`https://ffscouter.com`).
 *
 * SEC-01 applies to **every** host we talk to, not just Torn: FFScouter
 * authenticates with the user's registered Torn key in the query string, so a
 * full request URL is a secret. The shared mechanics live in
 * [KeyedUrlBuilder]; this object supplies the FFScouter host and keeps the
 * surface the FFScouter client already uses.
 *
 * See `reference/endpoints.md` for the endpoints this client is allowed to call.
 */
internal object FfScouterUrl {

    const val BASE_URL = "https://ffscouter.com"

    /** Replaces the key value in a URL with a fixed marker. Safe to log. */
    const val REDACTED_KEY = KeyedUrlBuilder.REDACTED_KEY

    private val builder =
        KeyedUrlBuilder(BASE_URL, Regex("https?://(?:www\\.)?ffscouter\\.com\\S*"))

    /** Builds the full request URL for [path] with [parameters] and the API [key]. */
    fun build(path: String, parameters: Map<String, String>, key: String): String =
        builder.build(path, parameters, key)

    /** Replaces the `key=...` query parameter in [url] with [REDACTED_KEY]. */
    fun redact(url: String): String = builder.redact(url)

    /**
     * Returns [t] with any FFScouter URL in its message redacted, so it is safe
     * to attach as an exception cause, log, or send to a crash reporter.
     */
    fun redactCause(t: Throwable): Throwable = builder.redactCause(t)
}