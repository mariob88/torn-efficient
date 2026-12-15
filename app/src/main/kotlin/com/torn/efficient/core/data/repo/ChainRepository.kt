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

    /** Advance the live chain counter by one (keeps the watcher snapshot intact). */
    suspend fun increment() {
        val existing = dao.getState() ?: ChainStateEntity()
        dao.upsertState(existing.copy(currentPosition = existing.currentPosition + 1, lastUpdated = now()))
    }

    /** Reset the live chain counter to zero (keeps the watcher snapshot intact). */
    suspend fun resetChain() {
        val existing = dao.getState() ?: ChainStateEntity()
        dao.upsertState(existing.copy(currentPosition = 0, lastUpdated = now()))
    }

    /**
     * Watcher: persist the latest API chain snapshot (plan §5.1). The
     * singleton row is overwritten; the old counter fields stay untouched.
     */
    suspend fun upsertChainSnapshot(snapshot: ChainStateEntity) {
        dao.upsertChainSnapshot(snapshot)
    }

    /** Watcher: the faction currently being watched, or null. */
    suspend fun watchFaction(): Long? = dao.getState()?.factionId

    /**
     * Watcher: record which faction is being watched (0 = stopped). Stored in
     * the `chain_state` singleton so START_STICKY restore works without the
     * process keeping state.
     */
    suspend fun setWatchFaction(factionId: Long) {
        val existing = dao.getState() ?: ChainStateEntity()
        dao.upsertState(existing.copy(factionId = factionId, lastUpdated = now()))
    }

    private fun now(): Long = System.currentTimeMillis()
}