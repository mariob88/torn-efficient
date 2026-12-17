package com.torn.efficient.core.api.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Hand-picked FFScouter API models — only the fields the app renders.
 *
 * Shapes verified against the live API (spec **v1.26.0**, 2026-12-15):
 * ```json
 * [ { "player_id": 123, "fair_fight": 155.83, "bs_estimate": 3755552899,
 *     "bs_estimate_human": "3.76b", "bss_public": 120185,
 *     "last_updated": 1797169072, "source": "bss", "distribution": null,
 *     "available_estimates": { ... }, "premium_insights_available": true } ]
 * ```
 *
 * Every field is optional/defaulted so a silent FFScouter change never crashes
 * decode (docs/performance-pitfalls.md #6 — model only what we use, leniently).
 */
@Serializable
data class FfScouterStatsDto(
    @SerialName("player_id") val playerId: Long = 0,
    @SerialName("fair_fight") val fairFight: Double? = null,
    @SerialName("bs_estimate") val bsEstimate: Long? = null,
    @SerialName("bs_estimate_human") val bsEstimateHuman: String? = null,
    @SerialName("bss_public") val bssPublic: Long? = null,
    @SerialName("last_updated") val lastUpdated: Long? = null,
    val source: String? = null,
    val distribution: FfScouterDistributionDto? = null,
    /**
     * **Do not gate UI on this.** Verified live: a free key receives `true` here
     * while `distribution` is still `null` — it means "premium insights exist
     * for this player", not "this response contains them". Render premium
     * fields only when the corresponding value is non-null.
     */
    @SerialName("premium_insights_available") val premiumInsightsAvailable: Boolean = false,
)

@Serializable
data class FfScouterDistributionDto(
    @SerialName("last_updated") val lastUpdated: Long? = null,
    @SerialName("distribution_human") val distributionHuman: String? = null,
    @SerialName("stats_percentage") val statsPercentage: FfScouterStatsPercentageDto? = null,
)

@Serializable
data class FfScouterStatsPercentageDto(
    val strength: Int? = null,
    val speed: Int? = null,
    val defense: Int? = null,
    val dexterity: Int? = null,
)

@Serializable
data class FfScouterCheckKeyDto(
    @SerialName("is_registered") val isRegistered: Boolean = false,
    @SerialName("is_premium") val isPremium: Boolean = false,
    @SerialName("premium_expires_at") val premiumExpiresAt: Long? = null,
    @SerialName("policy_update_required") val policyUpdateRequired: Boolean = false,
)

/**
 * FFScouter's error envelope: `{"code": 6, "error": "...", "source": "ffscouter"}`
 * with an optional `retry_after_seconds` on rate limits.
 */
@Serializable
data class FfScouterErrorDto(
    val code: Int = 0,
    val error: String = "",
    @SerialName("retry_after_seconds") val retryAfterSeconds: Int? = null,
)
