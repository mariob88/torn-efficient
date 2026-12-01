package com.torn.efficient.core.api

/**
 * Errors surfaced by the Torn API client.
 *
 * The Torn API can return a JSON error body with HTTP 200, so callers must be
 * able to distinguish these cases to drive backoff / re-auth instead of
 * retry-looping (docs/performance-pitfalls.md #4).
 */
sealed class ApiException(message: String, cause: Throwable? = null) :
    Exception(message, cause)

/** The API key is missing or invalid (error code 2 / "Incorrect key"). */
class InvalidKeyException(message: String = "Invalid API key") : ApiException(message)

/** The key is valid but lacks the access level for a selection. */
class AccessLevelException(message: String) : ApiException(message)

/** Daily read limit reached for an endpoint (error code 9 / 10 / 11). */
class DailyLimitException(message: String) : ApiException(message)

/** Client-side rate governor rejected/queued too long, or server 429. */
class RateLimitException(message: String) : ApiException(message)

/** Network / transport failure (offline, timeout, DNS…). */
class NetworkException(message: String, cause: Throwable? = null) : ApiException(message, cause)

/** Any other API-reported error (code != 0). */
class ApiResponseException(val code: Int, message: String) : ApiException("[$code] $message")