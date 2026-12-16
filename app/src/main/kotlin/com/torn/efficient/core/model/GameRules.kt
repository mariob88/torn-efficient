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
     * Energy recovery pace by donator status (issue #92): donators recover
     * 5 energy per 10 minutes (120 s/point), everyone else 5 per 15 minutes
     * (180 s/point). Derived from `profile.donator_status`, not from the
     * bar's `interval`/`increment`.
     */
    const val ENERGY_REGEN_SECONDS_DONATOR = 120
    const val ENERGY_REGEN_SECONDS_FREE = 180

    /** Fallback max energy: roughly tracks the player's level. */
    fun maxEnergy(level: Int): Int = level.coerceAtLeast(1)

    /** Fallback max nerve. */
    fun maxNerve(level: Int): Int = BASE_MAX_NERVE
}