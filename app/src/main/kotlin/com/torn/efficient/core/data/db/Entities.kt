package com.torn.efficient.core.data.db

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
    val status: String?,
    val energy: Int,
    val nerve: Int,
    val health: Int,
    val happy: Int,
    val money: Long,
    val chain: Int,
    val maxEnergy: Int,
    val maxNerve: Int,
    val maxHealth: Int,
    val maxHappy: Int,
    val energySecondsPerPoint: Int,
    val nerveSecondsPerPoint: Int,
    val jobName: String?,
    val jobPosition: String?,
    val travelDestination: String?,
    val travelDeparted: Long?,
    val travelArrived: Long?,
    val lastUpdated: Long,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}