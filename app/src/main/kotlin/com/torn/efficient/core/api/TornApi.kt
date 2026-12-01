package com.torn.efficient.core.api

import com.torn.efficient.core.model.TornEvent
import com.torn.efficient.core.model.UserStatus

/**
 * The single Torn API surface used by repositories. All calls go through the
 * [RateGovernor] inside the implementation (priority + coalescing + rate limit).
 */
interface TornApi {

    /** Combined status snapshot (basic + bars + cooldowns + travel + job) in ONE call. */
    suspend fun getStatus(): UserStatus

    /**
     * Recent events, newest first.
     * @param from fetch only events after this epoch-second (cursor, not a poll).
     */
    suspend fun getEvents(from: Long? = null, limit: Int = 25): List<TornEvent>

    /** True if the stored key is accepted by the API (cached by the caller). */
    suspend fun validateKey(): Boolean
}