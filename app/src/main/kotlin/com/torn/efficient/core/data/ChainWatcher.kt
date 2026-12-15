package com.torn.efficient.core.data

import android.util.Log
import com.torn.efficient.core.api.ApiException
import com.torn.efficient.core.api.RateLimitException
import com.torn.efficient.core.api.TornApi
import com.torn.efficient.core.api.model.ChainDto
import com.torn.efficient.core.data.db.ChainStateEntity
import com.torn.efficient.core.data.repo.ChainRepository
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
    }

    /** Stops watching; keeps the persisted watch faction so restore works. */
    fun stop() {
        stopped = true
        pollJob?.cancel()
        pollJob = null
        scope.launch { repository.setWatchFaction(0L) }
    }

    /** One immediate poll outside the loop (used by the UI refresh button). */
    fun pollOnce() {
        val id = factionId ?: return
        scope.launch { pollOnceInternal(id) }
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
        private const val BASE_BACKOFF_MS = 15_000L
        private const val TAG = "ChainWatcher"
    }
}
