package com.torn.efficient.core.api

import com.torn.efficient.core.api.model.ChainDto
import com.torn.efficient.core.api.model.FactionMemberDto
import com.torn.efficient.core.api.model.FactionSearchRowDto
import com.torn.efficient.core.api.model.FactionWarBundleDto
import com.torn.efficient.core.api.model.UserBasicProfileDto
import com.torn.efficient.core.api.model.UserListRowDto
import com.torn.efficient.core.api.model.UserSearchResponseDto
import com.torn.efficient.core.model.PlayerScout
import com.torn.efficient.core.model.Stock
import com.torn.efficient.core.model.StockDetail
import com.torn.efficient.core.model.StockRange
import com.torn.efficient.core.model.TornEvent
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.core.model.UserStock
import com.torn.efficient.core.model.WarInfo

/**
 * The single Torn API surface used by repositories. All calls go through the
 * [RateGovernor] inside the implementation (priority + coalescing + rate limit).
 */
interface TornApi {

    /**
     * Combined status snapshot (basic, bars, travel, job, money, job points,
     * work stats, cooldowns, education, battle stats, organized crimes, faction
     * and hall-of-fame ranks) in ONE call.
     */
    suspend fun getStatus(): UserStatus

    /**
     * The faction's active or next ranked war, if any.
     * @param factionId the player's faction — used to tell "our" side from the opponent.
     */
    suspend fun getRankedWar(factionId: Long): WarInfo?

    /**
     * One merged faction bundle: basic info, members, chain and — for our own
     * faction — the ranked-wars list, in a single request when the API supports
     * the multi-select shape.
     *
     * @param factionId null/own or a foreign faction id.
     * @param own true for our faction (adds `rankedwars`, `COOLDOWN` priority and
     *   the own-faction coalescing key); false fetches the enemy side only.
     */
    suspend fun getFactionWarBundle(
        factionId: Long?,
        own: Boolean = true,
    ): FactionWarBundleDto

    /** `/user/<id>/profile` as a player scout; null when the payload is unusable. */
    suspend fun getPlayerProfile(playerId: Long): PlayerScout?

    /** Course id → course name for education display (in-memory cached). */
    suspend fun getEducationCourseNames(): Map<Int, String>

    /**
     * How many events the user has not seen yet (Torn's `/user/newevents`).
     */
    suspend fun getUnseenEventCount(): Int

    /**
     * Recent events, newest first.
     * @param from fetch only events after this epoch-second (cursor, not a poll).
     */
    suspend fun getEvents(from: Long? = null, limit: Int = 25): List<TornEvent>

    /** True if the stored key is accepted by the API (cached by the caller). */
    suspend fun validateKey(): Boolean

    // --- chain watcher endpoints (plan §2) ---------------------------------

    /**
     * Current chain snapshot of a faction (`faction/<id>/chain`). When no
     * chain is running Torn still answers with an idle placeholder
     * (`max:10`, `timeout:0`, `end:<request time>`) — see plan §2.1.
     * Priority `CHAIN` (watcher polls it, not user taps); coalesced per faction.
     */
    suspend fun getFactionChain(factionId: Long, timestamp: Long? = null): ChainDto?

    /**
     * The caller's Torn target or enemy list (`user/list`). Needs a **Limited**
     * key; the API caps paging via `_metadata.links`. Priority `USER`.
     * @param cat `"Targets"` or `"Enemies"`.
     */
    suspend fun getUserList(cat: String): List<UserListRowDto>

    /**
     * All members of a faction with statuses (`faction/<id>/members`).
     * Priority `USER`; coalesced per faction.
     */
    suspend fun getFactionMembers(factionId: Long): List<FactionMemberDto>

    /**
     * Factions whose name matches [name] (`faction/search`). Priority `USER`.
     */
    suspend fun getFactionSearch(name: String): List<FactionSearchRowDto>

    /**
     * Advanced player search (`user/search`). Hard-capped at 25 rows per call
     * and throttled to 20 searches/min per player — keep the UI behind a
     * confirm button. Priority `USER`; coalesced per built filter string.
     */
    suspend fun searchUsers(query: SearchFilters.Query): UserSearchResponseDto

    /**
     * Single-player status block (`user/<id>/basic`) — the only way to get a
     * status object for an arbitrary player (search rows have none).
     * Priority `USER`; coalesced per player.
     */
    suspend fun getUserBasic(playerId: Long): UserBasicProfileDto?

    // --- stock market endpoints -------------------------------------------

    /**
     * All Torn stocks with market + bonus metadata (`torn/stocks`).
     * Public-key accessible; no performance/change fields in this payload.
     * Priority is parametric so the 15-minute background alert check can run
     * at `BACKGROUND` while tab refresh uses `USER`.
     */
    suspend fun getStocks(priority: ApiPriority = ApiPriority.USER): List<Stock>

    /**
     * One stock plus its chart for [range] (`torn/{id}/stocks?cat=...`).
     * The response also carries all six performance periods; history is
     * normalized oldest-first by the mapper.
     */
    suspend fun getStockDetail(
        stockId: Int,
        range: StockRange,
        priority: ApiPriority = ApiPriority.USER,
    ): StockDetail

    /**
     * The caller's stock holdings, purchase transactions and bonus progress
     * (`user/stocks`). Requires a **Limited** key; throws
     * [AccessLevelException] for a Public/Minimal key.
     */
    suspend fun getUserStocks(): List<UserStock>
}
