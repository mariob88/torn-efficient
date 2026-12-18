package com.torn.efficient.core.data.repo

import com.torn.efficient.core.api.TornApi
import com.torn.efficient.core.data.db.EventDao
import com.torn.efficient.core.data.mapper.toDomain
import com.torn.efficient.core.data.mapper.toEntity
import com.torn.efficient.core.model.TornEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/**
 * Events feed with cursor-based deltas (pitfall rule #4): we only ask the API for
 * events newer than the newest cached one, then upsert (dedupe by id).
 */
class EventsRepository(
    private val api: TornApi,
    private val dao: EventDao,
) {
    private val _unseenEventCount = MutableStateFlow(0)

    /**
     * Latest unseen-event count from Torn's own tracking (`/user/newevents`).
     * Shared so the Social tab badge and the events screen stay in sync, even
     * when the Social screen is not composed.
     */
    val unseenEventCount: StateFlow<Int> = _unseenEventCount.asStateFlow()

    fun observe(limit: Int = 200): Flow<List<TornEvent>> =
        dao.observe(limit).map { list -> list.map { it.toDomain() } }

    /**
     * How many events the user has not seen yet, per Torn's own tracking
     * (`/user/newevents`). Updates [unseenEventCount]; returns 0 on failure
     * because the indicator is optional.
     */
    suspend fun unseenCount(): Int = try {
        api.getUnseenEventCount().also { _unseenEventCount.value = it }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        _unseenEventCount.value = 0
        0
    }

    /** Drops the cached indicator after "Remove key" purges local data. */
    fun clearUnseenCount() {
        _unseenEventCount.value = 0
    }

    suspend fun refresh(limit: Int = 50): Result<Unit> = runCatching {
        val from = dao.newest()?.timestamp?.takeIf { it > 0 }
        val events = api.getEvents(from = from, limit = limit)
        if (events.isNotEmpty()) dao.upsertAll(events.map { it.toEntity() })
        // Keep the cache bounded; old events are rarely useful.
        dao.deleteOlderThan(System.currentTimeMillis() / 1000 - RETENTION_SECONDS)
    }

    private companion object {
        const val RETENTION_SECONDS = 60L * 60 * 24 * 30
    }
}