package com.torn.efficient.core.data.repo

import com.torn.efficient.core.api.SearchFilters
import com.torn.efficient.core.api.TornApi
import com.torn.efficient.core.api.model.ChainDto
import com.torn.efficient.core.api.model.FactionMemberDto
import com.torn.efficient.core.api.model.FactionSearchRowDto
import com.torn.efficient.core.api.model.FactionWarBundleDto
import com.torn.efficient.core.api.model.UserBasicProfileDto
import com.torn.efficient.core.api.model.UserListRowDto
import com.torn.efficient.core.api.model.UserSearchResponseDto
import com.torn.efficient.core.data.db.EventDao
import com.torn.efficient.core.data.db.EventEntity
import com.torn.efficient.core.model.PlayerScout
import com.torn.efficient.core.model.TornEvent
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.core.model.WarInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class EventsRepositoryTest {

    private class FakeApi : TornApi {
        var unseen: Int = 0
        var error: Exception? = null

        override suspend fun getUnseenEventCount(): Int {
            error?.let { throw it }
            return unseen
        }

        override suspend fun getStatus(): UserStatus = error("unused")
        override suspend fun getRankedWar(factionId: Long): WarInfo? = error("unused")
        override suspend fun getFactionWarBundle(factionId: Long?, own: Boolean): FactionWarBundleDto =
            error("unused")
        override suspend fun getPlayerProfile(playerId: Long): PlayerScout? = error("unused")
        override suspend fun getEducationCourseNames(): Map<Int, String> = error("unused")
        override suspend fun getEvents(from: Long?, limit: Int): List<TornEvent> = error("unused")
        override suspend fun validateKey(): Boolean = error("unused")
        override suspend fun getFactionChain(factionId: Long, timestamp: Long?): ChainDto? = error("unused")
        override suspend fun getUserList(cat: String): List<UserListRowDto> = error("unused")
        override suspend fun getFactionMembers(factionId: Long): List<FactionMemberDto> = error("unused")
        override suspend fun getFactionSearch(name: String): List<FactionSearchRowDto> = error("unused")
        override suspend fun searchUsers(query: SearchFilters.Query): UserSearchResponseDto = error("unused")
        override suspend fun getUserBasic(playerId: Long): UserBasicProfileDto? = error("unused")
        override suspend fun getStocks(priority: com.torn.efficient.core.api.ApiPriority) = error("unused")
        override suspend fun getStockDetail(stockId: Int, range: com.torn.efficient.core.model.StockRange, priority: com.torn.efficient.core.api.ApiPriority) = error("unused")
        override suspend fun getUserStocks(): List<com.torn.efficient.core.model.UserStock> = error("unused")
    }

    private class FakeDao : EventDao {
        override fun observe(limit: Int): Flow<List<EventEntity>> = flowOf(emptyList())
        override suspend fun newest(): EventEntity? = null
        override suspend fun upsertAll(events: List<EventEntity>) {}
        override suspend fun deleteOlderThan(before: Long) {}
        override suspend fun clear() {}
    }

    @Test
    fun `unseenCount publishes the count to the shared flow`() = runTest {
        val api = FakeApi().apply { unseen = 3 }
        val repo = EventsRepository(api, FakeDao())

        assertEquals(0, repo.unseenEventCount.value)
        assertEquals(3, repo.unseenCount())
        assertEquals(3, repo.unseenEventCount.value)

        api.unseen = 0
        assertEquals(0, repo.unseenCount())
        assertEquals(0, repo.unseenEventCount.value)
    }

    @Test
    fun `unseenCount failure returns zero and clears the badge flow`() = runTest {
        val api = FakeApi().apply { unseen = 4 }
        val repo = EventsRepository(api, FakeDao())
        assertEquals(4, repo.unseenCount())

        api.error = IllegalStateException("offline")
        assertEquals(0, repo.unseenCount())
        assertEquals(0, repo.unseenEventCount.value)
    }

    @Test
    fun `clearUnseenCount resets the shared flow`() = runTest {
        val api = FakeApi().apply { unseen = 5 }
        val repo = EventsRepository(api, FakeDao())
        assertEquals(5, repo.unseenCount())

        repo.clearUnseenCount()
        assertEquals(0, repo.unseenEventCount.value)
    }
}
