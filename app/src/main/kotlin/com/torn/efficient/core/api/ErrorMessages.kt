package com.torn.efficient.core.api

import android.util.Log

/**
 * SEC-12: centralised, safe error messages for the UI.
 *
 * Every known exception type maps to a fixed user-facing string. Unknown
 * exceptions return a generic message and log only the sanitised class name
 * (no message, no cause chain) so internal details never reach the screen.
 */
object ErrorMessages {

    private const val TAG = "ErrorMessages"

    fun forRefresh(e: Throwable): String = when (e) {
        is InvalidKeyException -> "API key invalid or expired — check the Account tab."
        is NetworkException -> "Couldn't reach Torn. Showing cached data."
        is DailyLimitException -> "Torn daily read limit reached. Try again later."
        is RateLimitException -> "Too many requests. Please wait a moment."
        is AccessLevelException -> "Your key lacks the access level for this data."
        is ApiResponseException -> "API error [${e.code}]."
        is ApiException -> "API error."
        else -> {
            Log.w(TAG, "Unhandled exception type: ${e::class.simpleName}")
            "Something went wrong. Try again later."
        }
    }

    fun forEvents(e: Throwable): String = when (e) {
        is InvalidKeyException -> "API key invalid or expired — check the Account tab."
        is NetworkException -> "Couldn't reach Torn. Showing cached events."
        is DailyLimitException -> "Torn daily read limit reached. Try again later."
        is RateLimitException -> "Too many requests. Please wait a moment."
        is AccessLevelException -> "Your key lacks the access level for this data."
        is ApiResponseException -> "API error [${e.code}]."
        is ApiException -> "API error."
        else -> {
            Log.w(TAG, "Unhandled exception type: ${e::class.simpleName}")
            "Something went wrong. Try again later."
        }
    }

    fun forFactionWar(e: Throwable): String = when (e) {
        is InvalidKeyException -> "API key invalid or expired."
        is NetworkException -> "Couldn't reach Torn."
        is DailyLimitException -> "Torn daily read limit reached."
        is RateLimitException -> "Too many requests. Please wait a moment."
        is AccessLevelException -> "Your key lacks the access level for this data."
        is ApiResponseException -> "API error [${e.code}]."
        is ApiException -> "API error."
        else -> {
            Log.w(TAG, "Unhandled exception type: ${e::class.simpleName}")
            "Something went wrong. Try again later."
        }
    }

    fun forSession(e: Throwable): String = when (e) {
        is NetworkException -> "Couldn't reach Torn. Your key is saved — verify again when you're back online."
        else -> {
            Log.w(TAG, "Unhandled exception type: ${e::class.simpleName}")
            "Couldn't verify the key. It remains saved — try again later."
        }
    }
}
