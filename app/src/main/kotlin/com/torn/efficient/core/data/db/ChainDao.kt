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

    @Query("SELECT * FROM chain_targets WHERE playerId = :playerId LIMIT 1")
    suspend fun getByPlayerId(playerId: Int): ChainTargetEntity?

    @Upsert
    suspend fun upsert(target: ChainTargetEntity): Long

    /** Bulk status merge from a `user/list` / `faction/{id}/members` sweep. */
    @Upsert
    suspend fun upsertAll(targets: List<ChainTargetEntity>)

    @Query("DELETE FROM chain_targets WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM chain_targets WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    /** SEC-11: wipe every chaining target when the API key is removed. */
    @Query("DELETE FROM chain_targets")
    suspend fun clearAll()

    @Query("UPDATE chain_targets SET active = 0")
    suspend fun clearActive()

    @Query("SELECT * FROM chain_state WHERE id = :id LIMIT 1")
    fun observeState(id: Int = ChainStateEntity.SINGLETON_ID): Flow<ChainStateEntity?>

    @Query("SELECT * FROM chain_state WHERE id = :id LIMIT 1")
    suspend fun getState(id: Int = ChainStateEntity.SINGLETON_ID): ChainStateEntity?

    @Upsert
    suspend fun upsertState(state: ChainStateEntity)

    /** SEC-11: wipe the live chain counter when the API key is removed. */
    @Query("DELETE FROM chain_state")
    suspend fun clearState()

    /** Watcher: persist the latest API chain snapshot (plan §5.1). */
    @Upsert
    suspend fun upsertChainSnapshot(state: ChainStateEntity)
}