package com.torn.efficient.core.api

import com.torn.efficient.core.api.model.ApiErrorDto

/**
 * Centralized mapping from Torn's published API error codes to [ApiException]
 * subtypes (SEC-16).
 *
 * Torn reports API errors in the response body with HTTP 200. Every client
 * ([TornApiV2] and [TornRequester]) funnels error bodies through
 * [throwIfApiError] so all endpoints share one documented mapping.
 *
 * Codes follow Torn's published list (https://www.torn.com/api.html#errorcodes):
 *
 * | Code | Meaning                                    | Exception             |
 * |------|--------------------------------------------|-----------------------|
 * | 2    | Incorrect key                              | [InvalidKeyException] |
 * | 5    | Too many requests                          | [RateLimitException]  |
 * | 7    | Incorrect ID-entity relation (private)     | [AccessLevelException]|
 * | 9    | API disabled                               | [ApiResponseException]|
 * | 10   | Key owner is in federal jail               | [ApiResponseException]|
 * | 11   | Key change error                           | [ApiResponseException]|
 * | 14   | Daily read limit reached                   | [DailyLimitException] |
 * | 16   | Access level of this key is not high enough| [AccessLevelException]|
 */
object TornApiErrors {

    /**
     * Parses [body] as a Torn API error envelope and throws the matching
     * [ApiException]. Bodies that are not errors (non-JSON, no `error` field,
     * or `code` 0) pass through silently.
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
            5 -> throw RateLimitException(message)
            7, 16 -> throw AccessLevelException(message)
            14 -> throw DailyLimitException(message)
            // 9 (API disabled), 10 (key owner in federal jail) and 11 (key
            // change error) have no dedicated subtype — they surface as a
            // generic API error carrying the code.
            else -> throw ApiResponseException(code, message)
        }
    }
}
