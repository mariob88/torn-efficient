package com.torn.efficient.core.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A chaining target. [position] orders the list; [active] marks the current target. */
@Entity(tableName = "chain_targets")
data class ChainTargetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val notes: String? = null,
    val position: Int = 0,
    val active: Boolean = false,
)

/** Single-row live chain position. */
@Entity(tableName = "chain_state")
data class ChainStateEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val currentPosition: Int = 0,
    val lastUpdated: Long = 0,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}