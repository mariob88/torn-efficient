package com.torn.efficient.core.data.repo

import com.torn.efficient.core.api.TornApi
import com.torn.efficient.core.data.db.EventDao
import com.torn.efficient.core.data.mapper.toDomain
import com.torn.efficient.core.data.mapper.toEntity
import com.torn.efficient.core.model.TornEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Events feed with cursor-based deltas (pitfall rule #4): we only ask the API for
 * events newer than the newest cached one, then upsert (dedupe by id).
 */
class EventsRepository(
    private val api: TornApi,
    private val dao: EventDao,
) {
    fun observe(limit: Int = 100): Flow<List<TornEvent>> =
        dao.observe(limit).map { list -> list.map { it.toDomain() } }

    suspend fun refresh(limit: Int = 25): Result<Unit> = runCatching {
        val from = dao.newest()?.timestamp?.takeIf { it > 0 }
        val events = api.getEvents(from = from, limit = limit)
        if (events.isNotEmpty()) dao.upsertAll(events.map { it.toEntity() })
        // Keep the cache bounded; old events are rarely useful.
        dao.deleteOlderThan(System.currentTimeMillis() / 1000 - 60L * 60 * 24 * 7)
    }
}