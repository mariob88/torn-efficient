package com.torn.efficient.core.data.repo

import com.torn.efficient.core.api.TornApi
import com.torn.efficient.core.api.toWarInfo
import com.torn.efficient.core.api.toWarMembers
import com.torn.efficient.core.api.toWarSide
import com.torn.efficient.core.model.PlayerScout
import com.torn.efficient.core.model.WarDetail
import com.torn.efficient.core.model.WarInfo
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Live faction-war detail for the floating war window.
 *
 * Nothing here is persisted: [refresh] is called only while the window is open
 * and the repository keeps the last good [WarDetail] in memory. The cheap
 * [WarInfo] is written back to [StatusRepository] so the Faction card behind
 * the window stays in sync without another `user` call.
 */
class FactionWarRepository(
    private val api: TornApi,
    private val statusRepository: StatusRepository,
) {
    private val _detail = MutableStateFlow<WarDetail?>(null)
    val detail: StateFlow<WarDetail?> = _detail.asStateFlow()

    /** Player scouts, cached for [SCOUT_TTL_MS]; tapping back and forth is free. */
    private val scoutCache = ConcurrentHashMap<Long, CachedScout>()

    private val refreshMutex = Mutex()

    /**
     * Fetch our bundle (and the enemy bundle when a war exists).
     *
     * @param war the cheap snapshot the caller already has; used when the
     *   merged bundle does not include `rankedwars`.
     */
    suspend fun refresh(ourFactionId: Long, war: WarInfo?): Result<Unit> =
        refreshMutex.withLock {
            runCatching {
                val own = api.getFactionWarBundle(ourFactionId, own = true)
                val warNow = if (own.rankedwars != null) {
                    own.rankedwars.orEmpty()
                        .filter { (it.end ?: 0L) == 0L }
                        .minByOrNull { it.start ?: Long.MAX_VALUE }
                        ?.toWarInfo(ourFactionId)
                } else {
                    war
                }

                val enemyId = warNow?.opponentId
                // A failed enemy call degrades only the enemy column, never the
                // whole window (the UI shows "Enemy unavailable").
                val enemy = enemyId?.let { id ->
                    runCatching { api.getFactionWarBundle(id, own = false) }.getOrNull()
                }

                val mergedWar = warNow?.copy(
                    opponentName = warNow.opponentName ?: enemy?.basic?.name,
                    opponentTag = warNow.opponentTag ?: enemy?.basic?.tag,
                )

                _detail.value = WarDetail(
                    war = mergedWar,
                    ourSide = own.toWarSide(ourFactionId),
                    enemySide = enemy?.toWarSide(enemyId ?: 0L),
                    ourMembers = own.toWarMembers(),
                    enemyMembers = enemy?.toWarMembers().orEmpty(),
                    fetchedAt = System.currentTimeMillis(),
                )

                // Keep the card in sync, but never write the same warp row twice.
                if (mergedWar != war) statusRepository.updateWar(mergedWar)
            }
        }

    /** Cached-or-fetched player profile. One API call per uncached player. */
    suspend fun scout(playerId: Long): Result<PlayerScout> {
        cachedScout(playerId)?.let { return Result.success(it) }
        return runCatching {
            val scout = api.getPlayerProfile(playerId)
                ?: error("Profile unavailable")
            scoutCache[playerId] = CachedScout(scout, System.currentTimeMillis())
            scout
        }
    }

    fun cachedScout(playerId: Long): PlayerScout? {
        val cached = scoutCache[playerId] ?: return null
        if (System.currentTimeMillis() - cached.fetchedAt > SCOUT_TTL_MS) {
            scoutCache.remove(playerId)
            return null
        }
        return cached.scout
    }

    private data class CachedScout(val scout: PlayerScout, val fetchedAt: Long)

    private companion object {
        const val SCOUT_TTL_MS = 5 * 60 * 1000L
    }
}
