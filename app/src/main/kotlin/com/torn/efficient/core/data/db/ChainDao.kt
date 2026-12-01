package com.torn.efficient.core.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ChainDao {

    @Query("SELECT * FROM chain_targets ORDER BY position ASC, id ASC")
    fun observeTargets(): Flow<List<ChainTargetEntity>>

    @Query("SELECT * FROM chain_targets ORDER BY position ASC, id ASC")
    suspend fun observeTargetsSnapshot(): List<ChainTargetEntity>

    @Query("SELECT * FROM chain_targets WHERE id = :id LIMIT 1")
    suspend fun getTarget(id: Long): ChainTargetEntity?

    @Upsert
    suspend fun upsert(target: ChainTargetEntity): Long

    @Query("DELETE FROM chain_targets WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE chain_targets SET active = 0")
    suspend fun clearActive()

    @Query("SELECT * FROM chain_state WHERE id = :id LIMIT 1")
    fun observeState(id: Int = ChainStateEntity.SINGLETON_ID): Flow<ChainStateEntity?>

    @Query("SELECT * FROM chain_state WHERE id = :id LIMIT 1")
    suspend fun getState(id: Int = ChainStateEntity.SINGLETON_ID): ChainStateEntity?

    @Upsert
    suspend fun upsertState(state: ChainStateEntity)
}