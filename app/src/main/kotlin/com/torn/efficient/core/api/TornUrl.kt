package com.torn.efficient.core.api

/**
 * Centralized URL construction for the Torn API v2 clients (SEC-01).
 *
 * The shared mechanics (query building, key redaction, cause sanitising) live
 * in [KeyedUrlBuilder]; this object supplies the Torn host and keeps the
 * surface the Torn clients already use.
 */
internal object TornUrl {

    const val BASE_URL = "https://api.torn.com/v2"

    /** Replaces the API key value in a URL with a fixed marker. Safe to log. */
    const val REDACTED_KEY = KeyedUrlBuilder.REDACTED_KEY

    private val builder =
        KeyedUrlBuilder(BASE_URL, Regex("https?://api\\.torn\\.com\\S*"))

    /** Builds the full request URL for [path] with [parameters] and the API [key]. */
    fun build(path: String, parameters: Map<String, String>, key: String): String =
        builder.build(path, parameters, key)

    /**
     * Replaces the `key=...` query parameter in [url] with [REDACTED_KEY].
     * Neither the key value nor the literal `key=` survives, so the result is
     * safe for logs, crash reports and exception messages.
     */
    fun redact(url: String): String = builder.redact(url)

    /**
     * Returns [t] with any Torn URL in its message redacted, so it is safe to
     * attach as an exception cause, log, or send to a crash reporter.
     *
     * The original throwable is never retained: its message would still hold
     * the raw URL.
     */
    fun redactCause(t: Throwable): Throwable = builder.redactCause(t)
}