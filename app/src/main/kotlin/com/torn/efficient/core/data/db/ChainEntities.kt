package com.torn.efficient.core.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Where a chain target row came from (plan §5.1/§5.7). */
enum class ChainOrigin { TARGET, ENEMY, FACTION, MANUAL }

/** A chaining target. [position] orders the list; [active] marks the current target. */
@Entity(tableName = "chain_targets")
data class ChainTargetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val notes: String? = null,
    val position: Int = 0,
    val active: Boolean = false,
    // --- chain watcher columns (Room v5, plan §5.1) — all nullable for legacy rows ---
    val playerId: Int? = null,
    val level: Int? = null,
    val factionId: Int? = null,
    /** Torn status state enum value, e.g. `Okay`, `Hospital`, `Jail`. */
    val state: String? = null,
    /** e.g. "Hospital", "OK". */
    val statusDescription: String? = null,
    /** e.g. "In hospital for 42 minutes". */
    val statusDetails: String? = null,
    /** Epoch seconds the status ends (hospital/jail/travel); drives the `until` scheduler. */
    val statusUntil: Long? = null,
    /** `Online` / `Idle` / `Offline` (last_action.status). */
    val lastActionStatus: String? = null,
    /** Epoch seconds of the last action. */
    val lastActionAt: Long? = null,
    /** Provenance of the row; defaults to MANUAL for legacy/manual rows. */
    val origin: String = ChainOrigin.MANUAL.name,
    /** Faction id for `FACTION` origin rows. */
    val originRef: Int? = null,
    /** Epoch millis of the last status check (diagnostics). */
    val lastCheckedAt: Long? = null,
)

/** Single-row live chain position + the latest API chain snapshot (plan §5.1). */
@Entity(tableName = "chain_state")
data class ChainStateEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val currentPosition: Int = 0,
    val lastUpdated: Long = 0,
    // --- chain watcher snapshot columns (Room v5, plan §5.1) ---
    val factionId: Long? = null,
    val chainId: Long? = null,
    val current: Int? = null,
    val max: Int? = null,
    val timeout: Int? = null,
    val modifier: Double? = null,
    val cooldown: Long? = null,
    val start: Long? = null,
    val end: Long? = null,
    /** `SystemClock.elapsedRealtime()` when the snapshot was fetched — the countdown interpolates from this. */
    val fetchedAtElapsed: Long? = null,
    /** Chain id of the previous snapshot; used by the alert state machine (reset fired set on change). */
    val lastChainId: Long? = null,
    /** Chain id of the last dropped/completed chain (ENDED detection). */
    val lastDroppedChainId: Long? = null,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}