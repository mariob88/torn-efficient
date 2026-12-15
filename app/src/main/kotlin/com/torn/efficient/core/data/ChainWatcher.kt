package com.torn.efficient.core.data

import android.util.Log
import com.torn.efficient.core.api.ApiException
import com.torn.efficient.core.api.RateLimitException
import com.torn.efficient.core.api.TornApi
import com.torn.efficient.core.api.model.ChainDto
import com.torn.efficient.core.data.db.ChainOrigin
import com.torn.efficient.core.data.db.ChainStateEntity
import com.torn.efficient.core.data.db.ChainTargetEntity
import com.torn.efficient.core.data.repo.ChainRepository
import com.torn.efficient.core.model.ChainPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** One watched target row, as the watcher needs it. */
data class WatchedTarget(
    val playerId: Long,
    val name: String?,
    val level: Int?,
    val factionId: Long?,
)

/**
 * The live chain state the watcher publishes, or null when there is no chain
 * data yet (never watched, purge, error before first success).
 */
data class ChainSnapshot(
    val factionId: Long,
    val chainId: Long,
    val current: Int,
    val max: Int,
    val timeoutSeconds: Long,
    val modifier: Double?,
    val cooldown: Long,
    val startEpoch: Long,
    val endEpoch: Long,
    val fetchedAtElapsed: Long,
    val lastChainId: Long,
    val lastDroppedChainId: Long,
)

/**
 * The chain watcher: a single coroutine loop that polls
 * `faction/{id}/chain` at the user-chosen cadence while watching, with
 * cache-bypassing, exponential-ish backoff on rate limits, and an idle cadence
 * when the chain has ended (cooldown > 0).
 *
 * The cadence is user data (10s/15s/30s chips in the chain card); the default
 * is 15s. The watcher never polls faster than the governor allows — chain
 * polls ride the `CHAIN` priority queue which jumps ahead of user traffic.
 *
 * Alert decisions go through the pure [ChainAlertStateMachine]; this class
 * only does IO: poll → machine → persist snapshot → hand the decision to the
 * [AlertSink].
 */
class ChainWatcher(
    private val repository: ChainRepository,
    private val api: TornApi,
    private val scope: CoroutineScope,
    private val clock: () -> Long,
    private val alertSink: AlertSink,
    /** Restores the alert-machine memory (fired mask + chain id) on [start]. */
    private val loadMemory: () -> ChainAlertStateMachine.Memory = { ChainAlertStateMachine.Memory() },
    /** Persists the alert-machine memory after every decision. */
    private val saveMemory: (ChainAlertStateMachine.Memory) -> Unit = {},
    /** Wall-clock epoch millis (Torn `until` fields are epoch seconds). */
    private val wallClock: () -> Long = { System.currentTimeMillis() },
    /**
     * Arms/cancels the OS exact alarm for the next threshold confirm poll
     * (plan §5.6): receives the next alarm's elapsed-realtime trigger, or
     * null to cancel. The in-process loop wake remains as the fallback.
     */
    private val alarmScheduler: (Long?) -> Unit = {},
) {

    /**
     * Where a decided alert goes. The notifier implements this; the unit test
     * records decisions instead.
     */
    fun interface AlertSink {
        fun onDecision(factionId: Long, decision: ChainAlertStateMachine.AlertDecision)
    }

    private var machine = ChainAlertStateMachine.Memory()

    private val _snapshot = MutableStateFlow<ChainSnapshot?>(null)
    val snapshot: StateFlow<ChainSnapshot?> = _snapshot.asStateFlow()

    private val _rateLimited = MutableStateFlow(false)
    /** True while rate-limited and backing off (drives the banner). */
    val rateLimited: StateFlow<Boolean> = _rateLimited.asStateFlow()

    private var pollJob: Job? = null

    private var statusJob: Job? = null

    @Volatile
    private var factionId: Long? = null

    @Volatile
    private var intervalMs: Long = DEFAULT_INTERVAL_MS

    @Volatile
    private var stopped: Boolean = false

    @Volatile
    private var consecutiveRateLimitErrors: Int = 0

    /**
     * Starts (or restarts) watching [factionId] at [intervalMs]. Idempotent:
     * restarting with the same values just re-arms the loop.
     */
    fun start(factionId: Long, intervalMs: Long) {
        stopped = false
        this.factionId = factionId
        this.intervalMs = intervalMs.coerceIn(MIN_INTERVAL_MS, MAX_INTERVAL_MS)
        // Restore the alert machine (fired mask + chain id) so thresholds do
        // not re-fire after an app restart mid-chain.
        machine = loadMemory()
        pollJob?.cancel()
        pollJob = scope.launch {
            repository.setWatchFaction(factionId)
            loop()
        }
        statusJob?.cancel()
        statusJob = scope.launch { statusLoop() }
    }

    /** Stops watching; keeps the persisted watch faction so restore works. */
    fun stop() {
        alarmScheduler(null)
        stopped = true
        pollJob?.cancel()
        pollJob = null
        statusJob?.cancel()
        statusJob = null
        scope.launch { repository.setWatchFaction(0L) }
    }

    /** One immediate poll outside the loop (used by the UI refresh button). */
    fun pollOnce() {
        if (stopped) return
        val id = factionId ?: return
        scope.launch { pollOnceInternal(id) }
    }

    /**
     * One confirm poll for an exact-alarm wake (plan §5.6), so a threshold
     * alert fires on time even while the device dozes. No-op when not
     * watching. Suspends until the poll (and any alert) completes.
     */
    suspend fun confirmPoll() {
        if (stopped) return
        val id = factionId ?: return
        pollOnceInternal(id)
    }

    private suspend fun pollOnceInternal(id: Long) {
        try {
            val chain = api.getFactionChain(id, timestamp = clock())
            onChain(id, chain)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Manual chain poll failed ($id): ${e.message}")
        }
    }

    /**
     * The `until`-driven status scheduler (plan §5.4): runs at a fixed 60 s
     * cadence while watching. Cheap bulk sources first (user/list, faction
     * members), then the per-player `until`-due top-ups.
     */
    private suspend fun statusLoop() {
        while (!stopped) {
            try {
                sweepStatuses()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Status sweep failed: ${e.message}")
            }
            delay(STATUS_SWEEP_INTERVAL_MS)
        }
    }

    /**
     * One status sweep across the local target list (plan §5.4):
     *
     * - TARGET/ENEMY rows refresh in bulk via `user/list` (1–2 calls, only
     *   for lists that actually have rows — needs a Limited key),
     * - FACTION rows refresh in bulk via `faction/<id>/members` (1 call per
     *   faction, max [MAX_FACTION_SWEEP] factions),
     * - MANUAL rows refresh individually via `user/<id>/basic`, only when
     *   their `until` is due (they get out then, +2 s grace) or the 5-minute
     *   safety sweep says so.
     *
     * Public so the UI can run a one-off burst when the tab opens while not
     * watching (statuses never refresh in the background otherwise).
     */
    suspend fun sweepStatuses() {
        val entities = repository.snapshot()
        if (entities.isEmpty()) return
        val nowSeconds = wallClock() / 1000L
        val byPlayerId = entities.filter { it.playerId != null }.associateBy { it.playerId!! }
        val updated = ArrayList<ChainPlayer>()

        // 1. Targets/Enemies lists: one bulk call per non-empty list.
        for ((origin, cat) in LIST_CATS) {
            if (entities.none { originOf(it) == origin }) continue
            try {
                val rows = api.getUserList(cat)
                for (row in rows) {
                    val pid = row.id?.toInt() ?: continue
                    val existing = byPlayerId[pid] ?: continue
                    updated += ChainMapper.fromListRow(row, origin, existing.position)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "user/list $cat sweep failed: ${e.message}")
            }
        }

        // 2. Imported factions: one members call per faction, capped.
        val factionIds = entities.mapNotNull { it.factionId }.distinct().sorted()
            .take(MAX_FACTION_SWEEP)
        for (fid in factionIds) {
            try {
                val members = api.getFactionMembers(fid.toLong())
                for (row in members) {
                    val pid = row.id?.toInt() ?: continue
                    val existing = byPlayerId[pid] ?: continue
                    updated += ChainMapper.fromMemberRow(row, fid.toLong(), existing.position)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "faction $fid members sweep failed: ${e.message}")
            }
        }

        // 3. Manual rows: individual polls only when due (§5.4 `until` trick).
        for (entity in entities) {
            val pid = entity.playerId ?: continue
            if (originOf(entity) != ChainOrigin.MANUAL) continue
            if (!isStatusDue(entity, nowSeconds)) continue
            try {
                val profile = api.getUserBasic(pid.toLong()) ?: continue
                updated += ChainMapper.fromBasic(profile, entity.position)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "user/$pid basic sweep failed: ${e.message}")
            }
        }

        if (updated.isNotEmpty()) repository.mergeStatuses(updated)
    }

    /**
     * The §5.4 rule: poll a player exactly when their status is expected to
     * change (`until` + 2 s grace), else fall back to the 5-minute safety
     * sweep measured from the last successful check.
     */
    private fun isStatusDue(entity: ChainTargetEntity, nowSeconds: Long): Boolean {
        val until = entity.statusUntil
        if (until != null && until > 0) return nowSeconds >= until + 2
        val lastChecked = entity.lastCheckedAt
        return lastChecked == null || (wallClock() - lastChecked) >= STATUS_SAFETY_SWEEP_MS
    }

    private fun originOf(entity: ChainTargetEntity): ChainOrigin =
        runCatching { ChainOrigin.valueOf(entity.origin) }.getOrDefault(ChainOrigin.MANUAL)

    private suspend fun loop() {
        var consecutiveErrors = 0
        while (!stopped) {
            val id = factionId ?: return
            try {
                val chain = api.getFactionChain(id, timestamp = clock())
                consecutiveErrors = 0
                consecutiveRateLimitErrors = 0
                _rateLimited.value = false
                // A decision may arm the next threshold alarm (e.g. a T30
                // confirm still ahead): wake at the alarm, not only at the
                // cadence boundary, so the confirm poll fires on time.
                val alarmAt = onChain(id, chain)
                var sleepMs = nextDelay(chain, intervalMs, consecutiveErrors)
                if (alarmAt != null) sleepMs = minOf(sleepMs, (alarmAt - clock()).coerceAtLeast(0L))
                delay(sleepMs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: RateLimitException) {
                consecutiveErrors++
                consecutiveRateLimitErrors++
                _rateLimited.value = true
                val backoff = backoffFor(consecutiveRateLimitErrors)
                Log.w(TAG, "Rate limited watching chain $id; backing off ${backoff}ms")
                delay(backoff)
            } catch (e: ApiException) {
                consecutiveErrors++
                Log.w(TAG, "Chain poll failed ($id): ${e.message}")
                delay(backoffFor(consecutiveErrors))
            } catch (e: Exception) {
                if (stopped) return
                consecutiveErrors++
                Log.w(TAG, "Chain poll failed ($id): ${e.message}")
                delay(backoffFor(consecutiveErrors))
            }
        }
    }

    /**
     * Feeds one reading through the alert machine, persists the snapshot and
     * hands the decision to the sink. Returns the elapsed-realtime offset of
     * the next armed threshold alarm (null = none) so the poll loop can wake
     * at the alarm time for the confirm poll.
     */
    private suspend fun onChain(id: Long, chain: ChainDto?): Long? {
        val reading = chain?.let { ChainAlertStateMachine.Reading.from(it) }
        val decision = reading?.let {
            ChainAlertStateMachine.onReading(
                memory = machine,
                reading = it,
                nowSeconds = clock() / 1000L,
                nowElapsed = clock(),
            )
        }
        if (decision != null) {
            machine = decision.memory
            // Persist the fired mask + chain id so thresholds do not re-fire
            // after an app restart mid-chain (plan §5.5).
            saveMemory(decision.memory)
        }
        if (chain != null) {
            val snapshot = ChainStateEntity(
                factionId = id,
                chainId = chain.id?.toLong(),
                current = chain.current,
                max = chain.max,
                timeout = chain.timeout,
                modifier = chain.modifier,
                cooldown = chain.cooldown?.toLong(),
                start = chain.start,
                end = chain.end,
                fetchedAtElapsed = clock(),
                lastChainId = chain.id?.toLong(),
                lastDroppedChainId = decision?.memory?.lastEndedChainId,
                lastUpdated = clock(),
            )
            repository.upsertChainSnapshot(snapshot)
            _snapshot.value = ChainSnapshot(
                factionId = id,
                chainId = chain.id?.toLong() ?: 0L,
                current = chain.current ?: 0,
                max = chain.max ?: 0,
                timeoutSeconds = (chain.timeout ?: 0).toLong(),
                modifier = chain.modifier,
                cooldown = (chain.cooldown ?: 0).toLong(),
                startEpoch = chain.start ?: 0L,
                endEpoch = chain.end ?: 0L,
                fetchedAtElapsed = clock(),
                lastChainId = chain.id?.toLong() ?: 0L,
                lastDroppedChainId = decision?.memory?.lastEndedChainId ?: 0L,
            )
        }
        if (decision != null) alertSink.onDecision(id, decision)
        // Arm (or cancel) the OS exact alarm for the next threshold so the
        // confirm poll also fires in Doze; skipped while lagging/idle
        // because the decision carries no next alarm then.
        alarmScheduler(decision?.nextAlarmAtElapsed)
        return decision?.nextAlarmAtElapsed
    }

    private fun backoffFor(consecutiveErrors: Int): Long =
        when {
            consecutiveErrors <= 1 -> BASE_BACKOFF_MS
            consecutiveErrors <= 2 -> BASE_BACKOFF_MS * 2
            else -> BASE_BACKOFF_MS * 4
        }

    private fun nextDelay(chain: ChainDto?, interval: Long, consecutiveErrors: Int): Long {
        if (consecutiveErrors > 0) return backoffFor(consecutiveErrors)
        if (chain == null) return interval
        // Idle cadence: the chain has ended and we are waiting for the next
        // one — the plan's "idle 2/min" budget. The live idle placeholder is
        // `id = 0, current = 0` (cooldown stays 0 while idle), so key on that
        // shape, not on cooldown > 0. A live chain polls at the user interval.
        val idle = (chain.id ?: 0) == 0 && (chain.current ?: 0) == 0
        return if (idle) IDLE_INTERVAL_MS else interval
    }

    companion object {
        const val DEFAULT_INTERVAL_MS = 15_000L
        const val MIN_INTERVAL_MS = 10_000L
        const val MAX_INTERVAL_MS = 30_000L
        const val IDLE_INTERVAL_MS = 30_000L
        /** Plan §5.4: list/members bulk refresh cadence while watching. */
        const val STATUS_SWEEP_INTERVAL_MS = 60_000L
        /** Plan §5.4: manual-row safety sweep when no `until` is known. */
        const val STATUS_SAFETY_SWEEP_MS = 5 * 60_000L
        /** Plan §5.4: cap on distinct factions refreshed per sweep. */
        const val MAX_FACTION_SWEEP = 3
        private val LIST_CATS = listOf(ChainOrigin.TARGET to "Targets", ChainOrigin.ENEMY to "Enemies")
        private const val BASE_BACKOFF_MS = 15_000L
        private const val TAG = "ChainWatcher"
    }
}
