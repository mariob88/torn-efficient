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

    private const val RATE_LIMIT = "Too many requests. Please wait a moment."
    private const val ACCESS_LEVEL = "Your key lacks the access level for this data."
    private const val GENERIC = "Something went wrong. Try again later."

    /**
     * The shared shape of the Torn error map: every screen maps the same
     * exception types to the same strings, except for the key, network and
     * daily-limit lines, which vary per screen and so are parameters.
     */
    private fun forTorn(
        e: Throwable,
        network: String,
        invalidKey: String = "API key invalid or expired — check the Account tab.",
        dailyLimit: String = "Torn daily read limit reached. Try again later.",
    ): String = when (e) {
        is InvalidKeyException -> invalidKey
        is NetworkException -> network
        is DailyLimitException -> dailyLimit
        is RateLimitException -> RATE_LIMIT
        is AccessLevelException -> ACCESS_LEVEL
        is ApiResponseException -> "API error [${e.code}]."
        is ApiException -> "API error."
        else -> {
            Log.w(TAG, "Unhandled exception type: ${e::class.simpleName}")
            GENERIC
        }
    }

    fun forRefresh(e: Throwable): String =
        forTorn(e, "Couldn't reach Torn. Showing cached data.")

    fun forEvents(e: Throwable): String =
        forTorn(e, "Couldn't reach Torn. Showing cached events.")

    fun forAuctions(e: Throwable): String =
        forTorn(e, "Couldn't reach Torn. Pull down to retry.")

    fun forFactionWar(e: Throwable): String = forTorn(
        e,
        "Couldn't reach Torn.",
        invalidKey = "API key invalid or expired.",
        dailyLimit = "Torn daily read limit reached.",
    )

    fun forSession(e: Throwable): String = when (e) {
        is NetworkException -> "Couldn't reach Torn. Your key is saved — verify again when you're back online."
        else -> {
            Log.w(TAG, "Unhandled exception type: ${e::class.simpleName}")
            "Couldn't verify the key. It remains saved — try again later."
        }
    }

    /**
     * FFScouter is a third-party tool: its failures must read as "estimates are
     * missing", never as a Torn problem, and never block the rest of the screen.
     */
    fun forFfScouter(e: Throwable): String = when (e) {
        is KeyNotRegisteredException ->
            "Your key isn't registered with FFScouter yet. Register it there to see estimates."
        is InvalidKeyException -> "API key invalid or expired — check the Account tab."
        is NetworkException -> "Couldn't reach FFScouter. Estimates are hidden."
        is RateLimitException -> "FFScouter is rate limiting requests. Estimates resume shortly."
        is AccessLevelException -> "FFScouter can't read this key's battle stats."
        is ApiResponseException -> when (e.code) {
            4010, 4011 -> "This account is banned from FFScouter."
            else -> "FFScouter error [${e.code}]."
        }

        is ApiException -> "FFScouter error."
        else -> {
            Log.w(TAG, "Unhandled exception type: ${e::class.simpleName}")
            "Estimates unavailable. Try again later."
        }
    }
}
