package com.torn.efficient.core.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Cached recent events. [id] is a stable hash so re-fetches upsert, not duplicate. */
@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey val id: String,
    val text: String,
    val timestamp: Long,
    val data: String?,
)