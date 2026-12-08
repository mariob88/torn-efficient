package com.torn.efficient.core.api

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import com.torn.efficient.core.api.model.ApiErrorDto

/**
 * Extracted HTTP request logic from [TornApiV2].
 *
 * Handles authentication, HTTP transport, error detection, and API error parsing.
 * Every forum API call goes through this + the [RateGovernor].
 */
class TornRequester(
    private val keyProvider: suspend () -> String?,
    private val client: HttpClient,
) {

    /**
     * Perform a GET request to the Torn API v2.
     * @param path the endpoint path (e.g. "forum/categories")
     * @param parameters query parameters (excluding the API key)
     * @return the raw response body as a string
     */
    suspend fun request(path: String, parameters: Map<String, String> = emptyMap()): String {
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
         */
        fun throwIfApiError(body: String) {
            val trimmed = body.trimStart()
            if (!trimmed.startsWith("{")) return
            val error = runCatching { TornJson.decodeFromString<ApiErrorDto>(body) }.getOrNull()
                ?: return
            val apiError = error.error ?: return
            val code = apiError.code ?: return
            if (code == 0) return
            val message = apiError.error ?: "API error $code"
            when (code) {
                2 -> throw InvalidKeyException(message)
                7 -> throw AccessLevelException(message)
                9, 10, 11 -> throw DailyLimitException(message)
                16 -> throw AccessLevelException(message)
                else -> throw ApiResponseException(code, message)
            }
        }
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
