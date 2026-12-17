package com.torn.efficient.core.model

/**
 * One player's battle-stat estimate from FFScouter.
 *
 * This is **additive** data: nothing in the app may treat it as a source of
 * truth for status, chain, score or any other Torn fact. When FFScouter has no
 * estimate for a player, [fairFight] and [bsEstimateHuman] are both null and the
 * UI renders a dash (see [isBlank]).
 */
data class PlayerEstimate(
    val playerId: Long,
    val fairFight: Double?,
    val bsEstimate: Long?,
    /** Pre-formatted by the API ("3.76b"), so the app does no scaling. */
    val bsEstimateHuman: String?,
    val source: EstimateSource,
    /** Epoch seconds of the last underlying estimate. */
    val updatedAt: Long?,
    /** Premium-only, e.g. "STR (60%) SPD (30%)". Null on a free key. */
    val distributionHuman: String?,
) {
    /** True when FFScouter knows the player but has no number to show. */
    val isBlank: Boolean get() = fairFight == null && bsEstimateHuman == null
}

/**
 * FairFight band driving the [com.torn.efficient.ui.components.FfBadge]
 * gradient (ADR-009). Pure, so the band boundaries are unit-testable; the
 * colors themselves live in the UI layer.
 *
 * Bands: `< 1.5` low (solid blue), `1.5..< 3` fair (blue→green),
 * `3..< 4` moderate (green→orange), `4..<= 5` high (orange→red),
 * `> 5` extreme (solid red).
 */
enum class FfBand { LOW, FAIR, MODERATE, HIGH, EXTREME }

/** Band for a FairFight ratio; null when the ratio is unknown. */
fun fairFightBand(fairFight: Double?): FfBand? = when {
    fairFight == null -> null
    fairFight < 1.5 -> FfBand.LOW
    fairFight < 3.0 -> FfBand.FAIR
    fairFight < 4.0 -> FfBand.MODERATE
    fairFight <= 5.0 -> FfBand.HIGH
    else -> FfBand.EXTREME
}

/** Where an estimate came from, as reported by FFScouter's `source` field. */
enum class EstimateSource(val label: String) {
    BSS("BSS"),
    PREMIUM("Premium"),
    SPIES("Spies"),
    UNKNOWN("—"),
    ;

    companion object {
        fun from(raw: String?): EstimateSource = when (raw?.lowercase()) {
            "bss" -> BSS
            "premium" -> PREMIUM
            "spies" -> SPIES
            else -> UNKNOWN
        }
    }
}

/**
 * FFScouter registration/premium state for the stored key, from `check-key`.
 *
 * @property registered false means the user has not signed up at ffscouter.com
 *   yet, which is the common first-run state and drives the setup card.
 */
data class FfScouterKeyStatus(
    val registered: Boolean,
    val premium: Boolean,
    val premiumExpiresAt: Long?,
    val policyUpdateRequired: Boolean,
)
