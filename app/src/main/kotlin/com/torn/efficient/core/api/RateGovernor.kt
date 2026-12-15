package com.torn.efficient.core.api

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.PriorityQueue
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

/**
 * Priority of an API call. Lower [ordinal] is served first.
 *
 * - [CHAIN] chain-watcher urgent polls (confirm an alert, hospital countdown).
 * - [USER] user-initiated (pull to refresh, screen open) — jumps the queue.
 * - [COOLDOWN] countdowns / time-critical background (travel, energy full).
 * - [BACKGROUND] opportunistic sync (WorkManager).
 */
enum class ApiPriority { CHAIN, USER, COOLDOWN, BACKGROUND }

/**
 * Single client-side governor for all Torn API traffic.
 *
 * Implements the hard rules from docs/performance-pitfalls.md #1/#2/#4:
 *  - **Priority** — user-initiated calls overtake background work (no head-of-line blocking).
 *  - **Rate limit** — token-bucket style: at most [callsPerMinute] calls per rolling minute.
 *  - **Coalescing** — identical in-flight requests (same [call] `key`) share one result.
 *
 * A single worker coroutine drains a priority queue, so ordering is deterministic
 * and there is never a naive shared FIFO. The worker sleeps between calls to honour
 * the rate limit; when idle it blocks on a [Channel] (no busy loop, no 1s timer).
 */
class RateGovernor(
    private val callsPerMinute: Int = DEFAULT_CALLS_PER_MINUTE,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    private data class Task(
        val priority: ApiPriority,
        val seq: Long,
        val key: String?,
        val deferred: CompletableDeferred<Any?>,
        val run: suspend () -> Any?,
    )

    private val queue = PriorityQueue<Task>(
        compareBy({ it.priority.ordinal }, { it.seq }),
    )
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<*>>()
    private val signal = Channel<Unit>(Channel.CONFLATED)
    private val queueMutex = Mutex()
    private val urgentMutex = Mutex()
    private var seq = 0L
    private var workerJob: Job? = null

    /** Milliseconds between two calls for the configured rate. */
    val intervalMs: Double get() = 60_000.0 / callsPerMinute.coerceAtLeast(1)

    fun start() {
        if (workerJob?.isActive == true) return
        workerJob = scope.launch { worker() }
    }

    fun stop() {
        workerJob?.cancel()
        workerJob = null
    }

    private suspend fun worker() {
        var lastRun = Long.MIN_VALUE
        while (coroutineContext.isActive) {
            val task = queueMutex.withLock { queue.poll() }
            if (task == null) {
                signal.receive()
                continue
            }
            // Honour the rate limit: wait until `interval` has elapsed since the last call.
            val now = clock()
            if (lastRun != Long.MIN_VALUE) {
                val wait = lastRun + intervalMs.toLong() - now
                if (wait > 0) delay(wait)
            }
            lastRun = clock()

            val result = try {
                task.run()
            } catch (t: Throwable) {
                task.deferred.completeExceptionally(t)
                task.key?.let { inFlight.remove(it, task.deferred) }
                null
            }
            if (task.deferred.isActive) {
                task.deferred.complete(result)
                task.key?.let { inFlight.remove(it, task.deferred) }
            }
        }
    }

    /**
     * Run [block] through the governor.
     *
     * @param key when non-null, concurrent calls with the same key share a single
     *   execution (in-flight coalescing); the second caller awaits the first result.
     */
    suspend fun <T> call(
        priority: ApiPriority,
        key: String? = null,
        block: suspend () -> T,
    ): T {
        val deferred: CompletableDeferred<Any?>
        if (key != null) {
            val fresh = CompletableDeferred<Any?>()
            val existing = inFlight.putIfAbsent(key, fresh)
            if (existing != null) {
                @Suppress("UNCHECKED_CAST")
                return (existing as CompletableDeferred<T>).await()
            }
            deferred = fresh
        } else {
            deferred = CompletableDeferred()
        }

        val task = Task(priority, seq++, key, deferred) { block() }
        queueMutex.withLock { queue.add(task) }
        signal.trySend(Unit)

        @Suppress("UNCHECKED_CAST")
        return (deferred.await() as T)
    }

    /**
     * Run [block] immediately, bypassing the pacing sleep — at most one urgent
     * call runs at a time (extra callers queue on [urgentMutex]) so a burst of
     * confirms can't stampede the API. Used for chain-watcher confirm polls
     * (plan §5.3/§5.5): an alert threshold needs a fresh reading *now*, not
     * after the pacing interval.
     */
    suspend fun <T> enqueueUrgent(block: suspend () -> T): T = urgentMutex.withLock { block() }

    companion object {
        /**
         * Conservative default. Torn's documented limit has varied (~15/min in the
         * pitfalls doc, higher today); the chain watcher's steady poll cadence
         * (plan §5.3) needs headroom, so this is set to 30/min. The governor is
         * also a courtesy to the game (docs/performance-pitfalls.md, rule #4).
         */
        const val DEFAULT_CALLS_PER_MINUTE = 30
    }
}