package com.torn.efficient.core.model

/**
 * Fallback bar caps and regen estimates.
 *
 * ⚠️ These are **fallbacks only**. The real values depend on the player's level,
 * donator status, property and per-bar modifiers — the API reports the
 * authoritative numbers in `bars.*.maximum` and `bars.*.{increment,interval}`,
 * which [com.torn.efficient.core.api.TornApiV2] uses. The values here are only
 * used when the API omits a bar so the UI still has *something* to render
 * (docs/performance-pitfalls.md #2/#3: countdowns are computed locally, zero
 * extra API spend). Torn balances change, so treat these as rough estimates —
 * they are isolated here so tuning is a one-line change.
 */
object GameRules {
    /** Fallback max health / happiness (real cap from `bars.life/happy.maximum`). */
    const val MAX_HEALTH = 100
    const val MAX_HAPPY = 100

    /** Fallback max nerve (real cap from `bars.nerve.maximum`). */
    const val BASE_MAX_NERVE = 10

    /** Fallback seconds per nerve point (real value from `interval/increment`). */
    const val NERVE_REGEN_SECONDS = 1800

    /**
     * Energy recovery arrives in fixed chunks (issue #92): Torn adds the
     * whole chunk at once, never point by point. Chunk size is 5 for
     * everyone; the interval between chunks depends on donator status —
     * donators get +5 every 10 minutes, free players +5 every 15 minutes.
     * Derived from `profile.donator_status`, not from the bar's
     * `interval`/`increment`.
     */
    const val ENERGY_REGEN_CHUNK = 5
    const val ENERGY_REGEN_CHUNK_SECONDS_DONATOR = 600
    const val ENERGY_REGEN_CHUNK_SECONDS_FREE = 900

    /** Fallback max energy: roughly tracks the player's level. */
    fun maxEnergy(level: Int): Int = level.coerceAtLeast(1)

    /** Fallback max nerve. */
    fun maxNerve(level: Int): Int = BASE_MAX_NERVE
}