package com.torn.efficient.core.model

/**
 * UI-facing domain models. Repositories map API DTOs into these and cache them;
 * the UI only ever sees these (never raw API shapes).
 */

data class UserStatus(
    val playerId: Long,
    val name: String,
    val level: Int,
    val rank: String?,
    /** Profile picture URL from Torn's image CDN. Null when the player has no custom picture. */
    val avatarUrl: String? = null,
    val status: String?,
    val energy: Int,
    val nerve: Int,
    val health: Int,
    val happy: Int,
    val money: Long,
    /** Torn points balance (v2 `money.points`); 0 when absent. */
    val points: Long = 0L,
    val chain: Int,
    /** Bar caps sourced from the API (`bars.*.maximum`); GameRules fallbacks if absent. */
    val maxEnergy: Int,
    val maxNerve: Int,
    val maxHealth: Int,
    val maxHappy: Int,
    /**
     * Seconds between energy regen chunks (Torn adds [GameRules.ENERGY_REGEN_CHUNK]
     * energy at once, never point by point): 600 for donators, 900 for free players.
     */
    val energyRegenChunkSeconds: Int,
    /** Local seconds-per-point regen (API `interval/increment`); GameRules fallback if absent. */
    val nerveSecondsPerPoint: Int,
    /**
     * Drug-addiction percentage shown by Torn's brain icon (v2 `icons`), or
     * null when the player has no addiction icon (the pill hides then).
     */
    val addictionPercent: Int? = null,
    val job: JobInfo?,
    val travel: TravelInfo?,
    /** All optional blocks are null when the key lacks access or the API omits them. */
    val cooldowns: Cooldowns? = null,
    val education: EducationInfo? = null,
    val battleStats: BattleStats? = null,
    val organizedCrime: OrganizedCrimeInfo? = null,
    val faction: FactionInfo? = null,
    val war: WarInfo? = null,
    val bank: BankInfo? = null,
    val hof: HofInfo? = null,
    /** Wall-clock ms when this snapshot was fetched (cache timestamp). */
    val lastUpdated: Long,
)

data class JobInfo(
    val name: String?,
    /** Job position (e.g. "Major" in the Army) — also used as the player's rank. */
    val position: String?,
    /** Points earned in the current job (v2 `jobpoints.jobs[job.name]`). */
    val points: Int? = null,
    val workStats: WorkStats? = null,
)

data class WorkStats(
    val endurance: Int,
    val intelligence: Int,
    val manualLabor: Int,
    val total: Int,
)

/** Active cooldowns as epoch seconds (already converted from the API's remaining seconds). */
data class Cooldowns(
    val drugUntil: Long? = null,
    val medicalUntil: Long? = null,
    val boosterUntil: Long? = null,
)

data class EducationInfo(
    val courseId: Int?,
    /** Resolved lazily via `v2/torn/education`; null falls back to the course id. */
    val courseName: String? = null,
    /** Epoch seconds when the course completes. */
    val until: Long? = null,
)

data class BattleStat(
    val value: Long,
    /** Net percentage modifier currently applied (e.g. -20 from drugs). */
    val modifier: Int = 0,
)

data class BattleStats(
    val strength: BattleStat,
    val defense: BattleStat,
    val speed: BattleStat,
    val dexterity: BattleStat,
    val total: Long,
) {
    fun all(): List<BattleStat> = listOf(strength, defense, speed, dexterity)
}

data class OrganizedCrimeInfo(
    val name: String,
    val difficulty: Int,
    val status: String,
    /** Epoch seconds when the crime is ready to execute, if planned. */
    val readyAt: Long? = null,
    /** Epoch seconds when the recruiting window closes. */
    val expiresAt: Long? = null,
)

data class FactionInfo(
    val id: Long,
    val name: String,
    val tag: String?,
    val position: String?,
)

/** The faction's active or next ranked war. */
data class WarInfo(
    val opponentName: String?,
    val mode: String?,
    val ourScore: Long,
    val theirScore: Long,
    val target: Long?,
    /** Epoch seconds; may be in the future (war scheduled but not started). */
    val start: Long?,
    /** Epoch seconds; null while the war is still running. */
    val end: Long?,
    val warId: Long? = null,
    val opponentId: Long? = null,
    val opponentTag: String? = null,
    val rules: List<String> = emptyList(),
    val ourChain: Int = 0,
    val theirChain: Int = 0,
    val winnerId: Long? = null,
)

data class BankInfo(
    val amount: Long,
    val profit: Long,
    /** Epoch seconds when the investment matures. */
    val until: Long?,
    val interestRate: Double?,
)

data class HofInfo(
    val attacks: Long,
    val defends: Long,
    /** Hall-of-fame placement (1 = best) on the battle-stats, rank and level boards. */
    val battleStatsPosition: Long? = null,
    val rankPosition: Long? = null,
    val levelPosition: Long? = null,
)

data class TravelInfo(
    val destination: String?,
    /** Epoch seconds; 0/absent when not travelling. */
    val departed: Long?,
    /** Epoch seconds when the user lands; 0/absent while in Torn. */
    val arrived: Long?,
)

data class TornEvent(
    val id: String,
    val text: String,
    val timestamp: Long,
    val data: String?,
)

/** Hospital / jail status derived from the player's status string + timers. */
data class DetentionInfo(
    val kind: DetentionKind,
    val status: String,
    /** Epoch seconds when released, if known. */
    val releaseAt: Long?,
)

enum class DetentionKind { HOSPITAL, JAIL, NONE }
