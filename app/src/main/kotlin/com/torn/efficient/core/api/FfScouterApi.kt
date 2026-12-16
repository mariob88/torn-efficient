package com.torn.efficient.core.api

import com.torn.efficient.core.model.FfScouterKeyStatus
import com.torn.efficient.core.model.PlayerEstimate

/**
 * The FFScouter API surface used by the app.
 *
 * FFScouter is a **third-party** community tool, not affiliated with Torn. A
 * dedicated FFScouter key — separate from the Torn API key, registered at
 * ffscouter.com — authenticates every call, so the app never holds a shared
 * key (see [FFScouter guidance](https://ffscouter.com/api-docs/guidance)).
 * Only these two read-only endpoints are modelled:
 *
 * | Path | Purpose | Spec | Limit |
 * |---|---|---|---|
 * | `GET /api/v1/get-stats` | battle-stat estimates, up to 205 ids | 1.26.0 | 120/min per IP |
 * | `GET /api/v1/check-key` | registration + premium state | 1.26.0 | 20/min per IP |
 *
 * Batch calls are mandatory: one request must cover a whole roster or chain
 * list, never one request per player.
 */
interface FfScouterApi {

    /**
     * Battle-stat estimates for [playerIds] (at most [MAX_TARGETS_PER_CALL] per
     * request — callers above that are chunked by
     * [com.torn.efficient.core.data.repo.FfScouterRepository]).
     *
     * The result contains an entry for every player the response described;
     * players FFScouter has no estimate for still appear, with an
     * [PlayerEstimate.isBlank] estimate.
     */
    suspend fun stats(playerIds: Collection<Long>): Map<Long, PlayerEstimate>

    /** Whether the stored key is registered at ffscouter.com and whether it is premium. */
    suspend fun checkKey(): FfScouterKeyStatus

    companion object {
        /** Hard cap of `/get-stats` (`code 4` above it). */
        const val MAX_TARGETS_PER_CALL = 205
    }
}
