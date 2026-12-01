package com.torn.efficient.core.model

/**
 * Game constants used to compute countdowns locally from cached state
 * (docs/performance-pitfalls.md #2/#3: notifications are computed locally,
 * zero extra API spend).
 *
 * ⚠️ Verify against the live API / game before relying on these — Torn balances
 * change. They are isolated here so tuning is a one-line change.
 */
object GameRules {
    /** Max health / happiness. */
    const val MAX_HEALTH = 100
    const val MAX_HAPPY = 100

    /** Base max nerve; Torn raises it with level in some ranges. */
    const val BASE_MAX_NERVE = 10

    /** Energy regen: +1 every [ENERGY_REGEN_SECONDS] seconds. */
    const val ENERGY_REGEN_SECONDS = 300

    /** Nerve regen: +1 every [NERVE_REGEN_SECONDS] seconds. */
    const val NERVE_REGEN_SECONDS = 1800

    /**
     * Max energy. In Torn, max energy tracks the player's level.
     * Kept as a function so the rule lives in one place.
     */
    fun maxEnergy(level: Int): Int = level.coerceAtLeast(1)

    /**
     * Max nerve. Base value today; bump if the live API reports a higher cap.
     */
    fun maxNerve(level: Int): Int = BASE_MAX_NERVE
}