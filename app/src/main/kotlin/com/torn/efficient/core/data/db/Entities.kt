package com.torn.efficient.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Single-row cache of the latest status snapshot (stale-while-revalidate). */
@Entity(tableName = "status")
data class StatusEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val playerId: Long,
    val name: String,
    val level: Int,
    val rank: String?,
    /** Torn profile picture URL; null = no custom picture, render the letter fallback. */
    val profileImageUrl: String? = null,
    val status: String?,
    val energy: Int,
    val nerve: Int,
    val health: Int,
    val happy: Int,
    val money: Long,
    /** Torn points balance (v2 `money.points`); 0 for legacy rows. */
    val points: Long = 0L,
    val chain: Int,
    val maxEnergy: Int,
    val maxNerve: Int,
    val maxHealth: Int,
    val maxHappy: Int,
    /**
     * Seconds between energy regen chunks (chunk = [com.torn.efficient.core.model.GameRules.ENERGY_REGEN_CHUNK]
     * energy). The column keeps its legacy name so no DB migration is needed;
     * the domain field is [com.torn.efficient.core.model.UserStatus.energyRegenChunkSeconds].
     */
    @ColumnInfo(name = "energySecondsPerPoint")
    val energyRegenChunkSeconds: Int,
    val nerveSecondsPerPoint: Int,
    /** Drug-addiction percentage from the `icons` selection; null = no addiction icon. */
    val addictionPercent: Int? = null,
    val jobName: String?,
    val jobPosition: String?,
    val travelDestination: String?,
    val travelDeparted: Long?,
    val travelArrived: Long?,
    val lastUpdated: Long,
    // Job details (v2 `jobpoints` + `workstats`).
    val jobPoints: Int? = null,
    val workEndurance: Int? = null,
    val workIntelligence: Int? = null,
    val workManualLabor: Int? = null,
    val workTotal: Int? = null,
    // Cooldowns, already converted to epoch seconds (null = ready).
    val drugUntil: Long? = null,
    val medicalUntil: Long? = null,
    val boosterUntil: Long? = null,
    // Education.
    val educationCourseId: Int? = null,
    val educationCourseName: String? = null,
    val educationUntil: Long? = null,
    // Battle stats.
    val battleStrength: Long? = null,
    val battleStrengthModifier: Int? = null,
    val battleDefense: Long? = null,
    val battleDefenseModifier: Int? = null,
    val battleSpeed: Long? = null,
    val battleSpeedModifier: Int? = null,
    val battleDexterity: Long? = null,
    val battleDexterityModifier: Int? = null,
    val battleTotal: Long? = null,
    // Organized crime.
    val ocName: String? = null,
    val ocDifficulty: Int? = null,
    val ocStatus: String? = null,
    val ocReadyAt: Long? = null,
    val ocExpiresAt: Long? = null,
    // Faction.
    val factionId: Long? = null,
    val factionName: String? = null,
    val factionTag: String? = null,
    val factionPosition: String? = null,
    // Ranked war (active or next).
    val warOpponent: String? = null,
    val warMode: String? = null,
    val warOurScore: Long? = null,
    val warTheirScore: Long? = null,
    val warTarget: Long? = null,
    val warStart: Long? = null,
    val warEnd: Long? = null,
    val warId: Long? = null,
    val warOpponentId: Long? = null,
    val warOpponentTag: String? = null,
    /** JSON-encoded [List]<String> of the war template rules. */
    val warRules: String? = null,
    val warOurChain: Int = 0,
    val warTheirChain: Int = 0,
    val warWinnerId: Long? = null,
    // City bank investment.
    val bankAmount: Long? = null,
    val bankProfit: Long? = null,
    val bankUntil: Long? = null,
    val bankRate: Double? = null,
    // Hall of fame.
    val hofAttacks: Long? = null,
    val hofDefends: Long? = null,
    val hofBattleStatsPosition: Long? = null,
    val hofRankPosition: Long? = null,
    val hofLevelPosition: Long? = null,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
