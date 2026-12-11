package com.torn.efficient.core.api

import com.torn.efficient.core.api.model.FactionWarBundleDto
import com.torn.efficient.core.model.PlayerScout
import com.torn.efficient.core.model.TornEvent
import com.torn.efficient.core.model.UserStatus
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
}
