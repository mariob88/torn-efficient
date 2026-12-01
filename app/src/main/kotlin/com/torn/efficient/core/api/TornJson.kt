package com.torn.efficient.core.api

import kotlinx.serialization.json.Json

/**
 * Lenient JSON for the Torn API.
 *
 * Rules from docs/performance-pitfalls.md #6 and possible-implementation.md:
 * Torn changes game state silently, so we must tolerate unknown fields and
 * never crash on them. We only model the endpoints we actually use.
 */
val TornJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
    coerceInputValues = true
    encodeDefaults = false
}