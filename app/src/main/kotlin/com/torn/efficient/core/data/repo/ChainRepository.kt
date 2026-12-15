package com.torn.efficient.core.data.repo

import com.torn.efficient.core.data.db.ChainDao
import com.torn.efficient.core.data.db.ChainOrigin
import com.torn.efficient.core.data.db.ChainStateEntity
import com.torn.efficient.core.data.db.ChainTargetEntity
import com.torn.efficient.core.model.ChainPlayer
import com.torn.efficient.core.model.isChainReady
import kotlinx.coroutines.flow.Flow

/**
 * Chaining targets + live chain position (plan §5.1). Rows are keyed by
 * Torn player id where known; import merges by [ChainPlayer.playerId] so
 * re-importing a player updates the row instead of duplicating it.
 */
class ChainRepository(private val dao: ChainDao) {

    fun observeTargets(): Flow<List<ChainTargetEntity>> = dao.observeTargets()

    fun observeState(): Flow<ChainStateEntity?> = dao.observeState()

    /** Current targets, one-shot (the `until` scheduler reads this). */
    suspend fun snapshot(): List<ChainTargetEntity> = dao.observeTargetsSnapshot()

    /** Outcome of [importPlayers]: newly inserted rows vs cap-skipped ones. */
    data class ImportResult(val added: Int, val skipped: Int)

    /**
     * Import/merge players (plan §5.7). Dedupe by player id: a row that
     * already exists for [ChainPlayer.playerId] is updated in place (keeping
     * its manual [ChainPlayer.position]); new rows append after the current
     * highest position until the [MAX_TARGETS] cap — further new rows are
     * reported as skipped (updates to existing rows always go through).
     */
    suspend fun importPlayers(players: List<ChainPlayer>): ImportResult {
        if (players.isEmpty()) return ImportResult(added = 0, skipped = 0)
        val existing = dao.observeTargetsSnapshot()
        var nextPosition = existing.maxOfOrNull { it.position }?.plus(1) ?: 0
        var rowCount = existing.size
        var added = 0
        var skipped = 0
        val toWrite = ArrayList<ChainTargetEntity>(players.size)
        val seen = HashSet<Int>()
        for (player in players) {
            val pid = player.playerId
            val current = pid?.let { p -> existing.firstOrNull { it.playerId == p } }
            if (current != null) {
                // Re-import: refresh status/provenance, keep the manual order.
                toWrite += current.copy(
                    name = player.name.ifBlank { current.name },
                    level = player.level ?: current.level,
                    factionId = player.factionId ?: current.factionId,
                    state = player.state ?: current.state,
                    statusDescription = player.lastActionStatus ?: current.statusDescription,
                    statusUntil = player.until ?: current.statusUntil,
                    lastActionStatus = player.lastActionStatus ?: current.lastActionStatus,
                    lastActionAt = player.lastActionAt ?: current.lastActionAt,
                    origin = player.origin.name,
                    originRef = player.originRef ?: current.originRef,
                    lastCheckedAt = System.currentTimeMillis(),
                )
                seen += pid!!
                continue
            }
            if (pid != null && !seen.add(pid)) continue // duplicate within one batch
            if (rowCount >= MAX_TARGETS) {
                skipped++
                continue
            }
            rowCount++
            added++
            toWrite += ChainTargetEntity(
                name = player.name,
                position = nextPosition++,
                playerId = pid,
                level = player.level,
                factionId = player.factionId,
                state = player.state,
                statusUntil = player.until,
                lastActionStatus = player.lastActionStatus,
                lastActionAt = player.lastActionAt,
                origin = player.origin.name,
                originRef = player.originRef,
                lastCheckedAt = player.lastActionAt,
            )
        }
        dao.upsertAll(toWrite)
        return ImportResult(added = added, skipped = skipped)
    }

    /**
     * Status merge from a `user/list` / `faction/<id>/members` /
     * `user/<id>/basic` sweep (plan §5.4): update the cached status fields
     * and stamp [ChainTargetEntity.lastCheckedAt]; rows that no longer exist
     * are left untouched (never silently deleted).
     */
    suspend fun mergeStatuses(players: List<ChainPlayer>) {
        if (players.isEmpty()) return
        val checkedAt = System.currentTimeMillis()
        val toWrite = ArrayList<ChainTargetEntity>(players.size)
        for (player in players) {
            val pid = player.playerId ?: continue
            val current = dao.getByPlayerId(pid) ?: continue
            toWrite += current.copy(
                name = player.name.ifBlank { current.name },
                level = player.level ?: current.level,
                factionId = player.factionId ?: current.factionId,
                state = player.state,
                statusUntil = player.until,
                lastActionStatus = player.lastActionStatus,
                lastActionAt = player.lastActionAt,
                lastCheckedAt = checkedAt,
            )
        }
        dao.upsertAll(toWrite)
    }

    /** Drag-to-reorder (plan §4): persist the new READY order as positions. */
    suspend fun reorder(ids: List<Long>) {
        if (ids.isEmpty()) return
        val byId = dao.observeTargetsSnapshot().associateBy { it.id }
        val toWrite = ids.mapIndexed { index, id -> byId[id]?.copy(position = index) }.filterNotNull()
        dao.upsertAll(toWrite)
    }

    /**
     * Legacy "link a player" (plan §4): attach a Torn player id to a
     * name-only row so it gains status/attack actions.
     */
    suspend fun attachPlayer(targetId: Long, playerId: Int) {
        val current = dao.getTarget(targetId) ?: return
        dao.upsert(current.copy(playerId = playerId, origin = ChainOrigin.MANUAL.name))
    }

    suspend fun deleteTarget(id: Long) = dao.delete(id)

    /** Remove every tracked player (chain list "Delete all"). */
    suspend fun deleteAllTargets() = dao.clearAll()

    /** Remove only the currently-unavailable players; returns how many. */
    suspend fun deleteUnavailableTargets(): Int {
        val ids = dao.observeTargetsSnapshot()
            .filter { !it.state.isChainReady() }
            .map { it.id }
        if (ids.isNotEmpty()) dao.deleteByIds(ids)
        return ids.size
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

    companion object {
        /** Hard cap on tracked chain targets (one search page, owner-chosen). */
        const val MAX_TARGETS = 25
    }
}