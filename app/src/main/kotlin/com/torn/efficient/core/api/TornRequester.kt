package com.torn.efficient.core.api

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode

/**
 * Extracted HTTP request logic from [TornApiV2].
 *
 * Handles authentication, HTTP transport, error detection, and API error parsing.
 * Every forum API call goes through this + the [RateGovernor] (production passes
 * a non-null [governor]; unit tests may omit it).
 */
class TornRequester(
    private val keyProvider: suspend () -> String?,
    private val client: HttpClient,
    private val governor: RateGovernor? = null,
) {

    /**
     * Perform a GET request to the Torn API v2 through the [RateGovernor].
     * @param path the endpoint path (e.g. "forum/categories")
     * @param parameters query parameters (excluding the API key)
     * @param priority governor queue priority; user-initiated reads use [ApiPriority.USER]
     * @param coalesceKey when non-null, concurrent identical requests share one execution
     * @return the raw response body as a string
     */
    suspend fun request(
        path: String,
        parameters: Map<String, String> = emptyMap(),
        priority: ApiPriority = ApiPriority.BACKGROUND,
        coalesceKey: String? = null,
    ): String = governor?.call(priority, coalesceKey) {
        requestNow(path, parameters)
    } ?: requestNow(path, parameters)

    private suspend fun requestNow(path: String, parameters: Map<String, String>): String {
        val key = keyProvider() ?: throw InvalidKeyException("No API key configured")
        // Centralized URL construction (SEC-01): the key lives in the query
        // string, so the full URL is a secret — never log it raw.
        val url = TornUrl.build(path, parameters, key)
        val response: HttpResponse = try {
            client.get(url)
        } catch (t: Throwable) {
            throw t.toNetworkException()
        }
        val body = response.bodyAsText()
        if (response.status == HttpStatusCode.TooManyRequests) {
            throw RateLimitException("HTTP 429 from Torn")
        }
        if (response.status.value !in 200..299) {
            throw NetworkException("HTTP ${response.status.value} from Torn")
        }
        // Torn reports errors in the body with HTTP 200 — inspect before decoding.
        throwIfApiError(body)
        return body
    }

    companion object {
        /**
         * Parse and throw the appropriate [ApiException] for API error bodies.
         * Delegates to [TornApiErrors] so every client shares one mapping
         * (SEC-16).
         */
        fun throwIfApiError(body: String) = TornApiErrors.throwIfApiError(body)
    }

    /**
     * Wrap transport failures in a [NetworkException] whose message and cause
     * never contain the request URL (SEC-01): Ktor's timeout messages embed
     * the full URL, so the raw throwable is replaced with a redacted copy.
     */
    private fun Throwable.toNetworkException(): NetworkException =
        when (this) {
            is NetworkException -> this
            is HttpRequestTimeoutException ->
                NetworkException("Torn request timed out", TornUrl.redactCause(this))
            else -> NetworkException("Network error contacting Torn", TornUrl.redactCause(this))
        }
}
