package com.torn.efficient.core.data.repo

import com.torn.efficient.core.api.FfScouterApi
import com.torn.efficient.core.model.EstimateSource
import com.torn.efficient.core.model.FfScouterKeyStatus
import com.torn.efficient.core.model.PlayerEstimate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locks down the batching/caching contract of [FfScouterRepository]: opt-in
 * gate, one request per batch, the 4-hour TTL, chunking at 205, shared
 * in-flight requests, and negative-result caching.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FfScouterRepositoryTest {

    private var now = 1_000_000L

    private fun repo(
        api: FfScouterApi,
        enabled: Boolean = true,
        ttlMs: Long = FfScouterRepository.DEFAULT_TTL_MS,
    ) = FfScouterRepository(
        api = api,
        enabled = { enabled },
        clock = { now },
        ttlMs = ttlMs,
        minSpacingMs = 0L,
    )

    private fun estimate(id: Long): PlayerEstimate = PlayerEstimate(
        playerId = id,
        fairFight = id.toDouble(),
        bsEstimate = id * 1_000_000L,
        bsEstimateHuman = "${id}m",
        source = EstimateSource.BSS,
        updatedAt = 1,
        distributionHuman = null,
    )

    private class FakeApi(
        private val onStats: suspend (List<Long>) -> Unit = {},
        private val statsBody: (Long) -> PlayerEstimate? = { null },
    ) : FfScouterApi {
        val calls = mutableListOf<List<Long>>()
        var statusCalls = 0
        var keyStatus = FfScouterKeyStatus(
            registered = true,
            premium = false,
            premiumExpiresAt = null,
            policyUpdateRequired = false,
        )

        override suspend fun stats(playerIds: Collection<Long>): Map<Long, PlayerEstimate> {
            calls += playerIds.toList()
            onStats(playerIds.toList())
            return playerIds.mapNotNull { id ->
                statsBody(id)?.let { id to it }
            }.toMap()
        }

        override suspend fun checkKey(): FfScouterKeyStatus {
            statusCalls++
            return keyStatus
        }
    }

    @Test
    fun `disabled makes no request and returns nothing`() = runTest {
        val api = FakeApi()
        val repo = repo(api, enabled = false)

        assertTrue(repo.estimates(listOf(1, 2)).isEmpty())
        assertTrue(api.calls.isEmpty())
        assertNull(repo.keyStatus())
        assertEquals(0, api.statusCalls)
    }

    @Test
    fun `one batch call covers a whole roster and is cached`() = runTest {
        val api = FakeApi(statsBody = { estimate(it) })
        val repo = repo(api)

        val first = repo.estimates(listOf(1, 2, 3))
        val second = repo.estimates(listOf(3, 2, 1))

        assertEquals(listOf(listOf(1L, 2L, 3L)), api.calls)
        assertEquals(mapOf(1L to estimate(1), 2L to estimate(2), 3L to estimate(3)), first)
        assertEquals(first, second)
        assertEquals(estimate(2), repo.cached(2))
    }

    @Test
    fun `the cache lives four hours`() = runTest {
        val api = FakeApi(statsBody = { estimate(it) })
        val repo = repo(api)

        repo.estimates(listOf(1))
        now += FfScouterRepository.DEFAULT_TTL_MS - 1
        repo.estimates(listOf(1))
        assertEquals("still fresh just under 4h", 1, api.calls.size)

        now += 2
        repo.estimates(listOf(1))
        assertEquals("refetched after 4h", 2, api.calls.size)
    }

    @Test
    fun `only the missing ids are requested`() = runTest {
        val api = FakeApi(statsBody = { estimate(it) })
        val repo = repo(api)

        repo.estimates(listOf(1, 2))
        repo.estimates(listOf(2, 3))

        assertEquals(listOf(listOf(1L, 2L), listOf(3L)), api.calls)
    }

    @Test
    fun `a roster above the hard cap is chunked at 205`() = runTest {
        val api = FakeApi(statsBody = { estimate(it) })
        val repo = repo(api)

        repo.estimates((1L..206L).toList())

        assertEquals(2, api.calls.size)
        assertEquals(205, api.calls[0].size)
        assertEquals(listOf(206L), api.calls[1])
    }

    @Test
    fun `concurrent callers share a single request`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val api = FakeApi(
            onStats = { gate.await() },
            statsBody = { estimate(it) },
        )
        val repo = repo(api)

        val first = async { repo.estimates(listOf(1, 2)) }
        val second = async { repo.estimates(listOf(2, 1)) }
        runCurrent()
        gate.complete(Unit)

        assertEquals(first.await(), second.await())
        assertEquals(1, api.calls.size)
    }

    @Test
    fun `a player with no estimate is cached instead of refetched`() = runTest {
        val api = FakeApi(statsBody = { id -> estimate(id).copy(fairFight = null, bsEstimateHuman = null) })
        val repo = repo(api)

        val first = repo.estimates(listOf(7)).getValue(7)
        val second = repo.estimates(listOf(7)).getValue(7)

        assertTrue(first.isBlank)
        assertEquals(first, second)
        assertEquals(1, api.calls.size)
    }

    @Test
    fun `clear drops every estimate`() = runTest {
        val api = FakeApi(statsBody = { estimate(it) })
        val repo = repo(api)

        repo.estimates(listOf(1))
        repo.clear()

        assertNull(repo.cached(1))
        repo.estimates(listOf(1))
        assertEquals(2, api.calls.size)
    }

    @Test
    fun `key status is only read when the feature is on`() = runTest {
        val api = FakeApi()
        val enabledRepo = repo(api, enabled = true)

        assertEquals(api.keyStatus, enabledRepo.keyStatus())
        assertEquals(1, api.statusCalls)
    }
}
