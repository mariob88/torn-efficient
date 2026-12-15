package com.torn.efficient.core.data.repo

import com.torn.efficient.core.data.db.ChainDao
import com.torn.efficient.core.data.db.ChainOrigin
import com.torn.efficient.core.data.db.ChainStateEntity
import com.torn.efficient.core.data.db.ChainTargetEntity
import com.torn.efficient.core.model.ChainPlayer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChainRepositoryTest {

    /** In-memory [ChainDao] mimicking Room upsert/ordering semantics. */
    private class FakeDao : ChainDao {
        private val rows = LinkedHashMap<Long, ChainTargetEntity>()
        private var nextId = 1L
        var state: ChainStateEntity? = null

        fun sorted(): List<ChainTargetEntity> = rows.values.sortedWith(compareBy({ it.position }, { it.id }))

        override fun observeTargets(): Flow<List<ChainTargetEntity>> = flowOf(sorted())
        override suspend fun observeTargetsSnapshot(): List<ChainTargetEntity> = sorted()
        override suspend fun getTarget(id: Long): ChainTargetEntity? = rows[id]
        override suspend fun getByPlayerId(playerId: Int): ChainTargetEntity? =
            rows.values.firstOrNull { it.playerId == playerId }

        override suspend fun upsert(target: ChainTargetEntity): Long {
            val stored = if (target.id == 0L) target.copy(id = nextId++) else target
            rows[stored.id] = stored
            return stored.id
        }

        override suspend fun upsertAll(targets: List<ChainTargetEntity>) {
            targets.forEach { upsert(it) }
        }

        override suspend fun delete(id: Long) {
            rows.remove(id)
        }

        override suspend fun deleteByIds(ids: List<Long>) {
            ids.forEach { rows.remove(it) }
        }

        override suspend fun clearAll() = rows.clear()
        override suspend fun clearActive() {}
        override fun observeState(id: Int): Flow<ChainStateEntity?> = flowOf(state)
        override suspend fun getState(id: Int): ChainStateEntity? = state
        override suspend fun upsertState(state: ChainStateEntity) {
            this.state = state
        }
        override suspend fun clearState() {
            state = null
        }
        override suspend fun upsertChainSnapshot(state: ChainStateEntity) {
            this.state = state
        }
    }

    private fun player(
        playerId: Int?,
        name: String,
        state: String? = "Okay",
        until: Long? = null,
        origin: ChainOrigin = ChainOrigin.MANUAL,
    ) = ChainPlayer(
        targetId = 0L,
        playerId = playerId,
        name = name,
        level = 42,
        factionId = 7,
        state = state,
        until = until,
        lastActionStatus = "Online",
        lastActionAt = 1_000L,
        origin = origin,
        originRef = 7,
        position = 0,
    )

    @Test
    fun `import inserts new players appended in order`() = runTest {
        val dao = FakeDao()
        val repo = ChainRepository(dao)

        repo.importPlayers(listOf(player(1, "One"), player(2, "Two")))

        val rows = dao.sorted()
        assertEquals(2, rows.size)
        assertEquals(listOf(0, 1), rows.map { it.position })
        assertEquals(listOf(1, 2), rows.map { it.playerId })
    }

    @Test
    fun `re-import updates in place and keeps manual position`() = runTest {
        val dao = FakeDao()
        val repo = ChainRepository(dao)
        repo.importPlayers(listOf(player(1, "One"), player(2, "Two")))
        repo.reorder(dao.sorted().reversed().map { it.id })

        repo.importPlayers(listOf(player(1, "One Renamed", state = "Hospital", until = 999L)))

        val rows = dao.sorted()
        assertEquals(2, rows.size)
        val one = rows.first { it.playerId == 1 }
        assertEquals("One Renamed", one.name)
        assertEquals("Hospital", one.state)
        assertEquals(999L, one.statusUntil)
        assertEquals(1, one.position) // reorder put Two first; re-import must not move One
    }

    @Test
    fun `duplicate player id within one batch is imported once`() = runTest {
        val dao = FakeDao()
        val repo = ChainRepository(dao)

        repo.importPlayers(listOf(player(1, "One"), player(1, "One Again")))

        assertEquals(1, dao.sorted().size)
    }

    @Test
    fun `legacy rows without a player id always insert`() = runTest {
        val dao = FakeDao()
        val repo = ChainRepository(dao)

        repo.importPlayers(listOf(player(null, "Legacy")))
        repo.importPlayers(listOf(player(null, "Legacy")))

        assertEquals(2, dao.sorted().size)
    }

    @Test
    fun `mergeStatuses updates cached status and stamps lastCheckedAt`() = runTest {
        val dao = FakeDao()
        val repo = ChainRepository(dao)
        repo.importPlayers(listOf(player(1, "One")))

        repo.mergeStatuses(listOf(player(1, "One", state = "Jail", until = 4242L), player(99, "Ghost")))

        val rows = dao.sorted()
        assertEquals(1, rows.size) // unknown pid 99 ignored, never inserted
        assertEquals("Jail", rows.single().state)
        assertEquals(4242L, rows.single().statusUntil)
        assertNotNull(rows.single().lastCheckedAt)
        assertTrue(rows.single().lastCheckedAt!! > 0)
    }

    @Test
    fun `reorder persists positions`() = runTest {
        val dao = FakeDao()
        val repo = ChainRepository(dao)
        repo.importPlayers(listOf(player(1, "One"), player(2, "Two"), player(3, "Three")))
        val ids = dao.sorted().map { it.id }

        repo.reorder(listOf(ids[2], ids[0], ids[1]))

        assertEquals(listOf(3, 1, 2), dao.sorted().map { it.playerId })
        assertEquals(listOf(0, 1, 2), dao.sorted().map { it.position })
    }

    @Test
    fun `import caps new rows at MAX_TARGETS and reports skipped`() = runTest {
        val dao = FakeDao()
        val repo = ChainRepository(dao)
        val batch = (1..(ChainRepository.MAX_TARGETS + 5)).map { player(it, "P$it") }

        val result = repo.importPlayers(batch)

        assertEquals(ChainRepository.MAX_TARGETS, result.added)
        assertEquals(5, result.skipped)
        assertEquals(ChainRepository.MAX_TARGETS, dao.sorted().size)
    }

    @Test
    fun `re-import at the cap still updates existing rows`() = runTest {
        val dao = FakeDao()
        val repo = ChainRepository(dao)
        repo.importPlayers((1..ChainRepository.MAX_TARGETS).map { player(it, "P$it") })

        val result = repo.importPlayers(listOf(player(1, "Renamed", state = "Jail", until = 77L)))

        assertEquals(0, result.added)
        assertEquals(0, result.skipped)
        assertEquals(ChainRepository.MAX_TARGETS, dao.sorted().size)
        val renamed = dao.sorted().first { it.playerId == 1 }
        assertEquals("Renamed", renamed.name)
        assertEquals("Jail", renamed.state)
    }

    @Test
    fun `deleteUnavailableTargets removes only unavailable rows`() = runTest {
        val dao = FakeDao()
        val repo = ChainRepository(dao)
        repo.importPlayers(
            listOf(
                player(1, "OkayOne", state = "Okay"),
                player(2, "Hosp", state = "Hospital", until = 999L),
                player(3, "Unknown", state = null),
                player(4, "Jailed", state = "Jail", until = 555L),
            )
        )

        val removed = repo.deleteUnavailableTargets()

        assertEquals(2, removed)
        assertEquals(listOf(1, 3), dao.sorted().map { it.playerId })
    }

    @Test
    fun `deleteAllTargets clears the whole list`() = runTest {
        val dao = FakeDao()
        val repo = ChainRepository(dao)
        repo.importPlayers(listOf(player(1, "One"), player(2, "Two")))

        repo.deleteAllTargets()

        assertTrue(dao.sorted().isEmpty())
    }

    @Test
    fun `attachPlayer links a legacy row and deleteTarget removes it`() = runTest {
        val dao = FakeDao()
        val repo = ChainRepository(dao)
        repo.importPlayers(listOf(player(null, "Legacy")))
        val legacy = dao.sorted().single()
        assertNull(legacy.playerId)

        repo.attachPlayer(legacy.id, 555)
        assertEquals(555, dao.getTarget(legacy.id)?.playerId)

        repo.deleteTarget(legacy.id)
        assertNull(dao.getTarget(legacy.id))
    }
}
