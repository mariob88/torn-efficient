package com.torn.efficient.core.data

import com.torn.efficient.core.api.RateLimitException
import com.torn.efficient.core.api.SearchFilters
import com.torn.efficient.core.api.TornApi
import com.torn.efficient.core.api.model.ChainDto
import com.torn.efficient.core.api.model.FactionMemberDto
import com.torn.efficient.core.api.model.FactionSearchRowDto
import com.torn.efficient.core.api.model.UserBasicProfileDto
import com.torn.efficient.core.api.model.UserListRowDto
import com.torn.efficient.core.api.model.UserSearchResponseDto
import com.torn.efficient.core.data.db.ChainDao
import com.torn.efficient.core.data.db.ChainStateEntity
import com.torn.efficient.core.data.db.ChainTargetEntity
import com.torn.efficient.core.data.repo.ChainRepository
import com.torn.efficient.core.model.TornEvent
import com.torn.efficient.core.model.UserStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Advances virtual time [ms] and runs everything scheduled by the new
 * instant: `advanceTimeBy` alone leaves tasks scheduled exactly at the
 * boundary pending, and the watcher schedules its next poll at that
 * exact instant.
 */
private fun TestScope.tick(ms: Long) {
    testScheduler.advanceTimeBy(ms)
    testScheduler.runCurrent()
}

/**
 * Drives the real [ChainWatcher] poll loop against fake IO on the coroutine
 * test dispatcher: cadence selection, idle cadence, rate-limit backoff,
 * alarm-time confirm wakes and the two-reading ENDED rule, end to end.
 */
class ChainWatcherTest {

    /** Records every chain poll (virtual time + timestamp arg) and serves scripted responses. */
    private class FakeApi : TornApi {
        val callTimes = mutableListOf<Long>()
        val timestamps = mutableListOf<Long?>()
        var clock: () -> Long = { 0 }
        var responder: () -> ChainDto? = { null }
        var error: Exception? = null

        override suspend fun getFactionChain(factionId: Long, timestamp: Long?): ChainDto? {
            callTimes += clock()
            timestamps += timestamp
            error?.let { throw it }
            return responder()
        }

        // The watcher only touches getFactionChain; the rest must simply exist.
        override suspend fun getStatus(): UserStatus = error("unused")
        override suspend fun getRankedWar(factionId: Long) = error("unused")
        override suspend fun getFactionWarBundle(factionId: Long?, own: Boolean) = error("unused")
        override suspend fun getPlayerProfile(playerId: Long) = error("unused")
        override suspend fun getEducationCourseNames(): Map<Int, String> = error("unused")
        override suspend fun getUnseenEventCount(): Int = error("unused")
        override suspend fun getEvents(from: Long?, limit: Int): List<TornEvent> = error("unused")
        override suspend fun validateKey(): Boolean = error("unused")
        override suspend fun getUserList(cat: String): List<UserListRowDto> = error("unused")
        override suspend fun getFactionMembers(factionId: Long): List<FactionMemberDto> = error("unused")
        override suspend fun getFactionSearch(name: String): List<FactionSearchRowDto> = error("unused")
        override suspend fun searchUsers(query: SearchFilters.Query): UserSearchResponseDto = error("unused")
        override suspend fun getUserBasic(playerId: Long): UserBasicProfileDto? = error("unused")
        override suspend fun getStocks(priority: com.torn.efficient.core.api.ApiPriority) = error("unused")
        override suspend fun getStockDetail(stockId: Int, range: com.torn.efficient.core.model.StockRange, priority: com.torn.efficient.core.api.ApiPriority) = error("unused")
        override suspend fun getUserStocks(): List<com.torn.efficient.core.model.UserStock> = error("unused")
    }

    /** In-memory stand-in for the Room DAO: only the state singleton is real. */
    private class FakeDao : ChainDao {
        var state: ChainStateEntity? = null
        var snapshots = 0

        override fun observeTargets(): Flow<List<ChainTargetEntity>> = flowOf(emptyList())
        override suspend fun observeTargetsSnapshot(): List<ChainTargetEntity> = emptyList()
        override suspend fun getTarget(id: Long): ChainTargetEntity? = null
        override suspend fun getByPlayerId(playerId: Int): ChainTargetEntity? = null
        override suspend fun upsert(target: ChainTargetEntity): Long = 1L
        override suspend fun upsertAll(targets: List<ChainTargetEntity>) {}
        override suspend fun delete(id: Long) {}
        override suspend fun deleteByIds(ids: List<Long>) {}
        override suspend fun clearAll() {}
        override suspend fun clearActive() {}
        override fun observeState(id: Int): Flow<ChainStateEntity?> = flowOf(state)
        override suspend fun getState(id: Int): ChainStateEntity? = state
        override suspend fun upsertState(state: ChainStateEntity) { this.state = state }
        override suspend fun clearState() { state = null }
        override suspend fun upsertChainSnapshot(state: ChainStateEntity) {
            snapshots += 1
            this.state = state
        }
    }

    private class Harness {
        val api = FakeApi()
        val dao = FakeDao()
        val decisions = mutableListOf<ChainAlertStateMachine.AlertDecision>()
        val alarms = mutableListOf<Long?>()

        fun watcher(scope: kotlinx.coroutines.CoroutineScope, clock: () -> Long) = ChainWatcher(
            repository = ChainRepository(dao),
            api = api,
            scope = scope,
            clock = clock,
            alertSink = ChainWatcher.AlertSink { _, decision -> decisions += decision },
            alarmScheduler = { alarms += it },
        )
    }

    private fun liveChain(id: Int = 7, current: Int = 5, max: Int = 10, timeout: Int = 120) =
        ChainDto(id = id, current = current, max = max, timeout = timeout, modifier = 1.0, cooldown = 0, start = 0, end = 0)

    private fun idleChain() = ChainDto(id = 0, current = 0, max = 0, timeout = 0, modifier = null, cooldown = 0, start = 0, end = 0)

    @Test
    fun `arms the exact alarm at the next threshold and cancels on stop`() = runTest {
        val h = Harness()
        h.api.clock = { testScheduler.currentTime }
        h.api.responder = { liveChain(timeout = 120) }
        val watcher = h.watcher(backgroundScope) { testScheduler.currentTime }
        watcher.start(factionId = 49319, intervalMs = 15_000)
        testScheduler.runCurrent() // first poll arms the T90 alarm

        assertTrue("expected an armed alarm, got ${h.alarms}", h.alarms.last() != null)
        watcher.stop()
        assertEquals(null, h.alarms.last())
    }

    @Test
    fun `idle chain arms no alarm`() = runTest {
        val h = Harness()
        h.api.clock = { testScheduler.currentTime }
        h.api.responder = { idleChain() }
        val watcher = h.watcher(backgroundScope) { testScheduler.currentTime }
        watcher.start(factionId = 49319, intervalMs = 15_000)
        testScheduler.runCurrent()

        assertEquals(null, h.alarms.last())
        watcher.stop()
    }

    @Test
    fun `confirmPoll polls once while watching and no-ops after stop`() = runTest {
        val h = Harness()
        h.api.clock = { testScheduler.currentTime }
        h.api.responder = { liveChain(timeout = 600) }
        val watcher = h.watcher(backgroundScope) { testScheduler.currentTime }
        watcher.start(factionId = 49319, intervalMs = 15_000)
        testScheduler.runCurrent()
        val callsAfterStart = h.api.callTimes.size

        watcher.confirmPoll()
        assertEquals(callsAfterStart + 1, h.api.callTimes.size)

        watcher.stop()
        watcher.confirmPoll()
        assertEquals(callsAfterStart + 1, h.api.callTimes.size)
    }

    @Test
    fun `polls at the user interval while the chain is live`() = runTest {
        val h = Harness()
        h.api.clock = { testScheduler.currentTime }
        h.api.responder = { liveChain(timeout = 600) }
        val watcher = h.watcher(backgroundScope) { testScheduler.currentTime }
        watcher.start(factionId = 49319, intervalMs = 15_000)
        testScheduler.runCurrent() // first poll happens immediately
        tick(45_000) // polls at 0, 15s, 30s, 45s
        watcher.stop()
        assertEquals(listOf(0L, 15_000L, 30_000L, 45_000L), h.api.callTimes)
    }

    @Test
    fun `idle chain drops to the 30s idle cadence`() = runTest {
        val h = Harness()
        h.api.clock = { testScheduler.currentTime }
        h.api.responder = { idleChain() }
        val watcher = h.watcher(backgroundScope) { testScheduler.currentTime }
        watcher.start(factionId = 49319, intervalMs = 15_000)
        testScheduler.runCurrent()
        tick(90_000) // idle → polls at 0, 30s, 60s, 90s (a live chain would poll 7 times)
        watcher.stop()
        assertEquals(listOf(0L, 30_000L, 60_000L, 90_000L), h.api.callTimes)
    }

    @Test
    fun `every chain poll cache-bypasses with a timestamp`() = runTest {
        val h = Harness()
        var fakeNow = 0L
        h.api.clock = { fakeNow }
        h.api.responder = { liveChain() }
        val watcher = h.watcher(backgroundScope) { fakeNow }
        watcher.start(factionId = 49319, intervalMs = 15_000)
        testScheduler.runCurrent()
        fakeNow += 15_000
        tick(15_000)
        fakeNow += 15_000
        tick(15_000)
        watcher.stop()
        assertEquals(listOf(0L, 15_000L, 30_000L), h.api.callTimes)
        // Only the chain poll carries the cache-bypass timestamp — never null here.
        assertTrue(h.api.timestamps.all { it != null })
    }

    @Test
    fun `rate limits back off 15s then 30s then 60s`() = runTest {
        val h = Harness()
        h.api.clock = { testScheduler.currentTime }
        h.api.error = RateLimitException("429 too many requests")
        val watcher = h.watcher(backgroundScope) { testScheduler.currentTime }
        watcher.start(factionId = 49319, intervalMs = 15_000)
        testScheduler.runCurrent() // poll 1 fails → 15s backoff
        tick(15_000) // poll 2 fails → 30s backoff
        tick(30_000) // poll 3 fails → 60s backoff
        tick(60_000) // poll 4 fails
        watcher.stop()
        assertEquals(4, h.api.callTimes.size)
        assertTrue(watcher.rateLimited.value)
    }

    @Test
    fun `an armed threshold alarm wakes the loop early for the confirm poll`() = runTest {
        val h = Harness()
        h.api.clock = { testScheduler.currentTime }
        // First reading: 95s remaining → T90 alarm armed 5s out.
        // Subsequent readings: 85s remaining → T90 has arrived (confirm poll).
        var first = true
        h.api.responder = {
            val t = if (first) { first = false; 95 } else 85
            liveChain(timeout = t)
        }
        val watcher = h.watcher(backgroundScope) { testScheduler.currentTime }
        watcher.start(factionId = 49319, intervalMs = 15_000)
        testScheduler.runCurrent() // poll 1 at t=0, alarm armed at +5s
        tick(5_000) // loop wakes at the alarm, not at the 15s cadence boundary
        watcher.stop()
        assertEquals(listOf(0L, 5_000L), h.api.callTimes)
        // The confirm poll fired T90.
        assertTrue(h.decisions.any { ChainThreshold.T90 in it.fired })
    }

    @Test
    fun `ended fires after two consecutive gone readings`() = runTest {
        val h = Harness()
        h.api.clock = { testScheduler.currentTime }
        val responses = ArrayDeque(listOf(liveChain(id = 7, timeout = 120), idleChain(), idleChain()))
        h.api.responder = { responses.removeFirstOrNull() ?: idleChain() }
        val watcher = h.watcher(backgroundScope) { testScheduler.currentTime }
        watcher.start(factionId = 49319, intervalMs = 15_000)
        testScheduler.runCurrent() // live reading at t=0 (alarm armed 30s out → cadence wins)
        tick(15_000) // gone reading 1 at t=15s
        tick(30_000) // gone reading 2 at t=45s (idle cadence) → ENDED
        watcher.stop()
        assertEquals(3, h.api.callTimes.size)
        val ended = h.decisions.filter { it.chainEnded }
        assertEquals(1, ended.size)
        assertTrue(ChainThreshold.ENDED in ended.single().fired)
    }

    @Test
    fun `stop halts the poll loop`() = runTest {
        val h = Harness()
        h.api.clock = { testScheduler.currentTime }
        h.api.responder = { liveChain(timeout = 600) }
        val watcher = h.watcher(backgroundScope) { testScheduler.currentTime }
        watcher.start(factionId = 49319, intervalMs = 15_000)
        testScheduler.runCurrent()
        tick(30_000)
        val pollsBeforeStop = h.api.callTimes.size
        watcher.stop()
        tick(60_000)
        assertEquals(pollsBeforeStop, h.api.callTimes.size)
    }
}
