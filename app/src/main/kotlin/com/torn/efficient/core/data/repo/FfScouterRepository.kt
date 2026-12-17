package com.torn.efficient.core.data.repo

import com.torn.efficient.core.api.FfScouterApi
import com.torn.efficient.core.model.FfScouterKeyStatus
import com.torn.efficient.core.model.PlayerEstimate
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Batch-and-cache layer over [FfScouterApi].
 *
 * Design rules (all of them are what keeps the feature "free" for the app):
 *
 *  - **Opt-in gate.** [enabled] is checked first; when it is false nothing
 *    touches the network and callers get an empty map. The feature is invisible
 *    until the user turns it on.
 *  - **One request per roster, not per player.** Callers pass every id they
 *    have; the repository chunks at 205 (`get-stats` hard cap) and caches the
 *    result per player.
 *  - **Four-hour cache.** FFScouter's guidance asks for at least one hour
 *    ("lower caches are unlikely to bring any benefit"); battle stats move
 *    slowly enough that four hours is still accurate while cutting requests
 *    further. Nothing here is persisted — no Room, no migration.
 *  - **Coalescing.** Concurrent callers (war window + chain tab) share one
 *    fetch; the mutex plus the re-check inside [fetch] guarantee no duplicate
 *    request for the same ids.
 *  - **Negative results are cached too.** A player FFScouter has no estimate
 *    for is stored as a blank [PlayerEstimate], so a coverage gap does not
 *    cause a refetch on every list change.
 */
class FfScouterRepository(
    private val api: FfScouterApi,
    private val enabled: () -> Boolean,
    private val clock: () -> Long = System::currentTimeMillis,
    private val ttlMs: Long = DEFAULT_TTL_MS,
    private val minSpacingMs: Long = DEFAULT_MIN_SPACING_MS,
) {

    private data class Cached(val estimate: PlayerEstimate, val fetchedAtMs: Long)

    private val cache = ConcurrentHashMap<Long, Cached>()
    private val fetchMutex = Mutex()
    private var lastRequestAtMs = 0L

    /**
     * Estimates for [playerIds], batched and cached.
     *
     * Returns only the players it knows about, in request order; an entry may be
     * [PlayerEstimate.isBlank] when FFScouter has no number for that player.
     * Never throws for a partially covered roster — a failed network call
     * propagates so the caller can show its usual inline error.
     */
    suspend fun estimates(playerIds: Collection<Long>): Map<Long, PlayerEstimate> {
        if (!enabled()) return emptyMap()
        val wanted = playerIds.filter { it > 0 }.distinct()
        if (wanted.isEmpty()) return emptyMap()

        val result = LinkedHashMap<Long, PlayerEstimate>(wanted.size)
        val missing = ArrayList<Long>()
        for (id in wanted) {
            val hit = fresh(id)
            if (hit != null) result[id] = hit else missing += id
        }
        if (missing.isNotEmpty()) result.putAll(fetch(missing))
        return result
    }

    /** Cached estimate for one player, if it is still within the TTL. */
    fun cached(playerId: Long): PlayerEstimate? = fresh(playerId)

    /**
     * Registration/premium state for the stored key, or null when the feature is
     * off (so a disabled feature cannot leak the key to a third party either).
     */
    suspend fun keyStatus(): FfScouterKeyStatus? {
        if (!enabled()) return null
        return api.checkKey()
    }

    /** SEC-11: "Remove key" and the off switch drop every estimate. */
    fun clear() {
        cache.clear()
        lastRequestAtMs = 0L
    }

    // --- internals ---------------------------------------------------------

    private suspend fun fetch(missing: List<Long>): Map<Long, PlayerEstimate> =
        fetchMutex.withLock {
            val result = LinkedHashMap<Long, PlayerEstimate>()
            // Re-check under the lock: another caller may have filled the cache
            // while this one waited, which is how two surfaces share one request.
            val pending = missing.filterNot { id ->
                val hit = fresh(id)
                if (hit != null) {
                    result[id] = hit
                    true
                } else {
                    false
                }
            }
            for (chunk in pending.chunked(FfScouterApi.MAX_TARGETS_PER_CALL)) {
                pace()
                val fetched = api.stats(chunk)
                val now = clock()
                fetched.forEach { (id, estimate) ->
                    cache[id] = Cached(estimate, now)
                    result[id] = estimate
                }
            }
            result
        }

    /** Keeps consecutive FFScouter calls apart without a global scheduler. */
    private suspend fun pace() {
        val sinceLast = clock() - lastRequestAtMs
        if (lastRequestAtMs > 0L && sinceLast < minSpacingMs) {
            delay(minSpacingMs - sinceLast)
        }
        lastRequestAtMs = clock()
    }

    private fun fresh(playerId: Long): PlayerEstimate? {
        val entry = cache[playerId] ?: return null
        return if (clock() - entry.fetchedAtMs <= ttlMs) entry.estimate else null
    }

    companion object {
        /**
         * Four hours: well above FFScouter's one-hour minimum, because Torn
         * battle stats do not move fast enough to justify more traffic.
         */
        const val DEFAULT_TTL_MS = 4L * 60L * 60L * 1000L

        /** Courtesy spacing between batch calls; two surfaces rarely overlap. */
        const val DEFAULT_MIN_SPACING_MS = 250L
    }
}
