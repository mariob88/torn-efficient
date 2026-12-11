package com.torn.efficient.core.api

import java.net.URLEncoder

/**
 * Centralized URL construction for the Torn API v2 clients (SEC-01).
 *
 * The API key travels in the query string — the official v2 API documents
 * `?key=` — so a full request URL is a secret. Rules for every client:
 *
 *  - Build request URLs only through [build].
 *  - Never log a raw URL: pass it through [redact] first.
 *  - Never attach a raw transport exception as a cause — Ktor's timeout
 *    messages embed the full request URL. Wrap it with [redactCause] instead.
 */
internal object TornUrl {

    const val BASE_URL = "https://api.torn.com/v2"

    /** Replaces the API key value in [url] with a fixed marker. The result is safe to log. */
    const val REDACTED_KEY = "REDACTED_KEY"

    /** Builds the full request URL for [path] with [parameters] and the API [key]. */
    fun build(path: String, parameters: Map<String, String>, key: String): String {
        val query = buildString {
            parameters.forEach { (name, value) ->
                if (isNotEmpty()) append('&')
                append(name).append('=').append(encode(value))
            }
            append("&key=").append(encode(key))
        }
        return "$BASE_URL/$path?$query"
    }

    /**
     * Replaces the `key=...` query parameter in [url] with [REDACTED_KEY].
     * Neither the key value nor the literal `key=` survives, so the result is
     * safe for logs, crash reports and exception messages.
     */
    fun redact(url: String): String = url.replace(KEY_PARAM_REGEX, REDACTED_KEY)

    /**
     * Returns [t] with any Torn URL in its message redacted, so it is safe to
     * attach as an exception cause, log, or send to a crash reporter.
     *
     * The original throwable is never retained: its message would still hold
     * the raw URL.
     */
    fun redactCause(t: Throwable): Throwable {
        val message = t.message ?: return t
        if (!TORN_URL_REGEX.containsMatchIn(message)) return t
        val redacted = message.replace(TORN_URL_REGEX) { redact(it.value) }
        return RuntimeException(redacted)
    }

    // Use the String charset overload for minSdk 24 compatibility.
    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private val KEY_PARAM_REGEX = Regex("key=[^&\\s]*")
    private val TORN_URL_REGEX = Regex("https?://api\\.torn\\.com\\S*")
}
