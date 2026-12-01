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
    val status: String?,
    val energy: Int,
    val nerve: Int,
    val health: Int,
    val happy: Int,
    val money: Long,
    val chain: Int,
    /** Bar caps sourced from the API (`bars.*.maximum`); GameRules fallbacks if absent. */
    val maxEnergy: Int,
    val maxNerve: Int,
    val maxHealth: Int,
    val maxHappy: Int,
    /** Local seconds-per-point regen (API `interval/increment`); GameRules fallback if absent. */
    val energySecondsPerPoint: Int,
    val nerveSecondsPerPoint: Int,
    val job: JobInfo?,
    val travel: TravelInfo?,
    /** Wall-clock ms when this snapshot was fetched (cache timestamp). */
    val lastUpdated: Long,
)

data class JobInfo(
    val name: String?,
    /** Job position (e.g. "Major" in the Army) — also used as the player's rank. */
    val position: String?,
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