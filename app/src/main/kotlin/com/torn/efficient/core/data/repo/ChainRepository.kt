package com.torn.efficient.core.data.repo

import com.torn.efficient.core.data.db.ChainDao
import com.torn.efficient.core.data.db.ChainStateEntity
import com.torn.efficient.core.data.db.ChainTargetEntity
import kotlinx.coroutines.flow.Flow

/**
 * Chaining targets + live chain position (P1). Purely local state — no API spend
 * while idle; the chain only updates when the user acts (pitfall rule #3).
 */
class ChainRepository(private val dao: ChainDao) {

    fun observeTargets(): Flow<List<ChainTargetEntity>> = dao.observeTargets()

    fun observeState(): Flow<ChainStateEntity?> = dao.observeState()

    suspend fun addTarget(name: String, notes: String?): Long {
        val position = dao.observeTargetsSnapshot().size
        return dao.upsert(
            ChainTargetEntity(name = name.trim(), notes = notes?.trim(), position = position),
        )
    }

    suspend fun renameTarget(id: Long, name: String, notes: String?) {
        val existing = dao.getTarget(id) ?: return
        dao.upsert(existing.copy(name = name.trim(), notes = notes?.trim()))
    }

    suspend fun deleteTarget(id: Long) = dao.delete(id)

    /** Make [id] the single active target. */
    suspend fun setActive(id: Long) {
        dao.clearActive()
        val target = dao.getTarget(id) ?: return
        dao.upsert(target.copy(active = true))
    }

    /** Advance the live chain counter by one. */
    suspend fun increment() {
        val current = dao.getState()?.currentPosition ?: 0
        dao.upsertState(ChainStateEntity(currentPosition = current + 1, lastUpdated = now()))
    }

    /** Reset the live chain counter to zero. */
    suspend fun resetChain() {
        dao.upsertState(ChainStateEntity(currentPosition = 0, lastUpdated = now()))
    }

    private fun now(): Long = System.currentTimeMillis()
}