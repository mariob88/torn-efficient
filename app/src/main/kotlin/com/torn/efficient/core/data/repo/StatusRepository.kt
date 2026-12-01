package com.torn.efficient.core.data.repo

import com.torn.efficient.core.api.TornApi
import com.torn.efficient.core.data.db.StatusDao
import com.torn.efficient.core.data.mapper.toDomain
import com.torn.efficient.core.data.mapper.toEntity
import com.torn.efficient.core.model.UserStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Cache is the source of truth for the UI (pitfall rule #1/#5): screens observe
 * Room and render instantly; [refresh] updates the cache in the background.
 */
class StatusRepository(
    private val api: TornApi,
    private val dao: StatusDao,
) {
    fun observe(): Flow<UserStatus?> = dao.observe().map { it?.toDomain() }

    suspend fun current(): UserStatus? = dao.get()?.toDomain()

    /** Fetch a fresh snapshot and write through to cache. */
    suspend fun refresh(): Result<UserStatus> = runCatching {
        val status = api.getStatus()
        dao.upsert(status.toEntity())
        status
    }
}