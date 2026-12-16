package com.torn.efficient.core.api

import java.net.URLEncoder

/**
 * Centralized URL construction for the FFScouter API (`https://ffscouter.com`).
 *
 * SEC-01 applies to **every** host we talk to, not just Torn: FFScouter
 * authenticates with the user's registered Torn key in the query string, so a
 * full request URL is a secret. Same rules as [TornUrl]:
 *
 *  - Build request URLs only through [build].
 *  - Never log a raw URL: pass it through [redact] first.
 *  - Never attach a raw transport exception as a cause — Ktor's timeout
 *    messages embed the full request URL. Wrap it with [redactCause] instead.
 *
 * See `reference/endpoints.md` for the endpoints this client is allowed to call.
 */
internal object FfScouterUrl {

    const val BASE_URL = "https://ffscouter.com"

    /** Replaces the key value in a URL with a fixed marker. Safe to log. */
    const val REDACTED_KEY = "REDACTED_KEY"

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
        return "$BASE_URL/$path?$query"
    }

    /** Replaces the `key=...` query parameter in [url] with [REDACTED_KEY]. */
    fun redact(url: String): String = url.replace(KEY_PARAM_REGEX, REDACTED_KEY)

    /**
     * Returns [t] with any FFScouter URL in its message redacted, so it is safe
     * to attach as an exception cause, log, or send to a crash reporter.
     */
    fun redactCause(t: Throwable): Throwable {
        val message = t.message ?: return t
        if (!FFSCOUTER_URL_REGEX.containsMatchIn(message)) return t
        val redacted = message.replace(FFSCOUTER_URL_REGEX) { redact(it.value) }
        return RuntimeException(redacted)
    }

    // Use the String charset overload for minSdk 24 compatibility.
    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private val KEY_PARAM_REGEX = Regex("key=[^&\\s]*")
    private val FFSCOUTER_URL_REGEX = Regex("https?://(?:www\\.)?ffscouter\\.com\\S*")
}
