package com.torn.efficient.core.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface StatusDao {

    @Query("SELECT * FROM status WHERE id = :id LIMIT 1")
    fun observe(id: Int = StatusEntity.SINGLETON_ID): Flow<StatusEntity?>

    @Query("SELECT * FROM status WHERE id = :id LIMIT 1")
    suspend fun get(id: Int = StatusEntity.SINGLETON_ID): StatusEntity?

    @Upsert
    suspend fun upsert(status: StatusEntity)

    @Query("DELETE FROM status")
    suspend fun clear()
}