package com.torn.efficient.core.api

import java.net.URLEncoder

/**
 * Request-URL builder and secret sanitizer shared by every keyed HTTP client
 * (SEC-01).
 *
 * Torn and FFScouter both authenticate with the user's key in the query
 * string — the official Torn v2 API documents `?key=` — so a full request URL
 * is a secret. The rules that keep it that way are implemented once here:
 *
 *  - Build request URLs only through [build].
 *  - Never log a raw URL: pass it through [redact] first.
 *  - Never attach a raw transport exception as a cause — Ktor's timeout
 *    messages embed the full request URL. Wrap it with [redactCause] instead.
 */
internal class KeyedUrlBuilder(
    private val baseUrl: String,
    private val hostRegex: Regex,
) {
    /** Replaces the API key value in [url] with a fixed marker. Safe to log. */
    fun redact(url: String): String = url.replace(KEY_PARAM_REGEX, REDACTED_KEY)

    /**
     * Returns [t] with any request URL for this host redacted in its message,
     * so it is safe to attach as an exception cause, log, or send to a crash
     * reporter. The original throwable is never retained: its message would
     * still hold the raw URL.
     */
    fun redactCause(t: Throwable): Throwable {
        val message = t.message ?: return t
        if (!hostRegex.containsMatchIn(message)) return t
        val redacted = message.replace(hostRegex) { redact(it.value) }
        return RuntimeException(redacted)
    }

    /** Builds the full request URL for [path] with [parameters] and the API [key]. */
    fun build(path: String, parameters: Map<String, String>, key: String): String {
        val query = buildString {
            parameters.forEach { (name, value) ->
                if (isNotEmpty()) append('&')
                append(name).append('=').append(encode(value))
            }
            if (isNotEmpty()) append('&')
            append("key=").append(encode(key))
        }
        return "$baseUrl/$path?$query"
    }

    // Use the String charset overload for minSdk 24 compatibility.
    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    companion object {
        const val REDACTED_KEY = "REDACTED_KEY"
        private val KEY_PARAM_REGEX = Regex("key=[^&\\s]*")
    }
}