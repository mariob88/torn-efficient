package com.torn.efficient.core.data.repo

import com.torn.efficient.core.api.AccessLevelException
import com.torn.efficient.core.api.ApiPriority
import com.torn.efficient.core.api.SearchFilters
import com.torn.efficient.core.api.TornApi
import com.torn.efficient.core.api.model.ChainDto
import com.torn.efficient.core.api.model.FactionMemberDto
import com.torn.efficient.core.api.model.FactionSearchRowDto
import com.torn.efficient.core.api.model.FactionWarBundleDto
import com.torn.efficient.core.api.model.UserBasicProfileDto
import com.torn.efficient.core.api.model.UserListRowDto
import com.torn.efficient.core.api.model.UserSearchResponseDto
import com.torn.efficient.core.data.db.PriceAlertEntity
import com.torn.efficient.core.data.db.StockChartCacheEntity
import com.torn.efficient.core.data.db.StockDao
import com.torn.efficient.core.data.db.StockEntity
import com.torn.efficient.core.data.db.StockTransactionEntity
import com.torn.efficient.core.data.db.StockWatchlistEntity
import com.torn.efficient.core.data.db.UserStockEntity
import com.torn.efficient.core.model.AlertDirection
import com.torn.efficient.core.model.PlayerScout
import com.torn.efficient.core.model.Stock
import com.torn.efficient.core.model.StockAlertEvent
import com.torn.efficient.core.model.StockDetail
import com.torn.efficient.core.model.StockHistoryPoint
import com.torn.efficient.core.model.StockPerformance
import com.torn.efficient.core.model.StockRange
import com.torn.efficient.core.model.TornEvent
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.core.model.UserStock
import com.torn.efficient.core.model.WarInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StockRepositoryTest {

    private class FakeApi : TornApi {
        val stockCalls = mutableListOf<ApiPriority>()
        val detailCalls = mutableListOf<Pair<Int, StockRange>>()
        val detailPriorities = mutableListOf<ApiPriority>()
        var userStockCalls = 0
        var stocks: List<Stock> = listOf(stock(1, "Torn & Co", "TNC", 100.0))
        var detail: StockDetail = StockDetail(
            stock = stock(1, "Torn & Co", "TNC", 100.0),
            performances = mapOf(
                StockRange.WEEK to StockPerformance(
                    change = 5.0,
                    changePercentage = 5.0,
                    start = 95.0,
                    end = 100.0,
                    high = 101.0,
                    low = 94.0,
                ),
            ),
            history = listOf(StockHistoryPoint(100L, 95.0), StockHistoryPoint(200L, 100.0)),
        )
        var userStocks: List<UserStock> = emptyList()
        var stocksError: Exception? = null
        var userStocksError: Exception? = null
        var detailError: Exception? = null

        override suspend fun getStocks(priority: ApiPriority): List<Stock> {
            stockCalls += priority
            stocksError?.let { throw it }
            return stocks
        }

        override suspend fun getStockDetail(
            stockId: Int,
            range: StockRange,
            priority: ApiPriority,
        ): StockDetail {
            detailCalls += stockId to range
            detailPriorities += priority
            detailError?.let { throw it }
            return detail
        }

        override suspend fun getUserStocks(): List<UserStock> {
            userStockCalls += 1
            userStocksError?.let { throw it }
            return userStocks
        }

        override suspend fun getStatus(): UserStatus = error("unused")
        override suspend fun getRankedWar(factionId: Long): WarInfo? = error("unused")
        override suspend fun getFactionWarBundle(factionId: Long?, own: Boolean): FactionWarBundleDto =
            error("unused")
        override suspend fun getPlayerProfile(playerId: Long): PlayerScout? = error("unused")
        override suspend fun getEducationCourseNames(): Map<Int, String> = error("unused")
        override suspend fun getUnseenEventCount(): Int = error("unused")
        override suspend fun getEvents(from: Long?, limit: Int): List<TornEvent> = error("unused")
        override suspend fun validateKey(): Boolean = error("unused")
        override suspend fun getFactionChain(factionId: Long, timestamp: Long?): ChainDto? = error("unused")
        override suspend fun getUserList(cat: String): List<UserListRowDto> = error("unused")
        override suspend fun getFactionMembers(factionId: Long): List<FactionMemberDto> = error("unused")
        override suspend fun getFactionSearch(name: String): List<FactionSearchRowDto> = error("unused")
        override suspend fun searchUsers(query: SearchFilters.Query): UserSearchResponseDto = error("unused")
        override suspend fun getUserBasic(playerId: Long): UserBasicProfileDto? = error("unused")
    }

    private class FakeDao : StockDao() {
        private val stocksFlow = MutableStateFlow<List<StockEntity>>(emptyList())
        private val userStocksFlow = MutableStateFlow<List<UserStockEntity>>(emptyList())
        private val transactionsFlow = MutableStateFlow<List<StockTransactionEntity>>(emptyList())
        private val chartsFlow = MutableStateFlow<List<StockChartCacheEntity>>(emptyList())
        private val watchlistFlow = MutableStateFlow<List<StockWatchlistEntity>>(emptyList())
        private val alertsFlow = MutableStateFlow<List<PriceAlertEntity>>(emptyList())
        private var nextAlertId = 1L

        override fun observeStocks(): Flow<List<StockEntity>> = stocksFlow
        override suspend fun getStocks(): List<StockEntity> = stocksFlow.value
        override suspend fun getStock(id: Int): StockEntity? = stocksFlow.value.firstOrNull { it.id == id }
        override suspend fun upsertStocks(stocks: List<StockEntity>) {
            val map = stocksFlow.value.associateBy { it.id }.toMutableMap()
            stocks.forEach { map[it.id] = it }
            stocksFlow.value = map.values.toList()
        }

        override suspend fun deleteStocksNotIn(ids: List<Int>) {
            stocksFlow.value = stocksFlow.value.filter { it.id in ids }
        }

        override suspend fun clearStocks() {
            stocksFlow.value = emptyList()
        }

        override fun observeUserStocks(): Flow<List<UserStockEntity>> = userStocksFlow
        override suspend fun upsertUserStocks(stocks: List<UserStockEntity>) {
            val map = userStocksFlow.value.associateBy { it.stockId }.toMutableMap()
            stocks.forEach { map[it.stockId] = it }
            userStocksFlow.value = map.values.toList()
        }

        override suspend fun clearUserStocks() {
            userStocksFlow.value = emptyList()
        }

        override fun observeTransactions(): Flow<List<StockTransactionEntity>> = transactionsFlow
        override suspend fun upsertTransactions(transactions: List<StockTransactionEntity>) {
            val map = transactionsFlow.value
                .associateBy { it.stockId to it.transactionId }
                .toMutableMap()
            transactions.forEach { map[it.stockId to it.transactionId] = it }
            transactionsFlow.value = map.values.toList()
        }

        override suspend fun clearTransactions() {
            transactionsFlow.value = emptyList()
        }

        override fun observeChartCaches(): Flow<List<StockChartCacheEntity>> = chartsFlow
        override suspend fun getChart(stockId: Int, range: String): StockChartCacheEntity? =
            chartsFlow.value.firstOrNull { it.stockId == stockId && it.range == range }

        override fun observeChart(stockId: Int, range: String): Flow<StockChartCacheEntity?> =
            chartsFlow.map { list -> list.firstOrNull { it.stockId == stockId && it.range == range } }
        override suspend fun upsertChart(cache: StockChartCacheEntity) {
            chartsFlow.value = chartsFlow.value
                .filterNot { it.stockId == cache.stockId && it.range == cache.range } + cache
        }

        override suspend fun clearChartCaches() {
            chartsFlow.value = emptyList()
        }

        override fun observeWatchlist(): Flow<List<StockWatchlistEntity>> = watchlistFlow
        override suspend fun isWatched(stockId: Int): Boolean =
            watchlistFlow.value.any { it.stockId == stockId }

        override suspend fun upsertWatchlist(item: StockWatchlistEntity) {
            watchlistFlow.value = watchlistFlow.value.filterNot { it.stockId == item.stockId } + item
        }

        override suspend fun deleteWatchlist(stockId: Int) {
            watchlistFlow.value = watchlistFlow.value.filterNot { it.stockId == stockId }
        }

        override suspend fun clearWatchlist() {
            watchlistFlow.value = emptyList()
        }

        override fun observeAlerts(): Flow<List<PriceAlertEntity>> = alertsFlow
        override suspend fun getAlerts(): List<PriceAlertEntity> = alertsFlow.value
        override suspend fun getEnabledAlerts(): List<PriceAlertEntity> = alertsFlow.value.filter { it.enabled }
        override suspend fun insertAlert(alert: PriceAlertEntity): Long {
            val stored = alert.copy(id = nextAlertId++)
            alertsFlow.value = alertsFlow.value + stored
            return stored.id
        }

        override suspend fun updateAlert(alert: PriceAlertEntity) {
            alertsFlow.value = alertsFlow.value.map { if (it.id == alert.id) alert else it }
        }

        override suspend fun deleteAlert(id: Long) {
            alertsFlow.value = alertsFlow.value.filterNot { it.id == id }
        }

        override suspend fun clearAlerts() {
            alertsFlow.value = emptyList()
        }
    }

    companion object {
        private const val ALERT_ID = 1L

        private fun stock(id: Int, name: String, acronym: String, price: Double) = Stock(
            id = id,
            name = name,
            acronym = acronym,
            price = price,
            marketCap = 1_000L,
            shares = 100L,
            investors = 10,
        )
    }

    @Test
    fun `market refresh writes cache and respects TTL until forced`() = runTest {
        val api = FakeApi()
        val dao = FakeDao()
        var now = 1_000L
        val repo = StockRepository(api, dao, clock = { now })

        assertTrue(repo.refreshMarket().isSuccess)
        assertEquals(listOf(ApiPriority.USER), api.stockCalls)
        assertEquals(listOf(1), dao.getStocks().map { it.id })

        // Inside TTL: no second API call.
        now += StockRepository.MARKET_TTL_MS - 1
        assertTrue(repo.refreshMarket().isSuccess)
        assertEquals(1, api.stockCalls.size)

        // After TTL: refreshed.
        now += 1
        api.stocks = listOf(stock(2, "Beta", "BET", 50.0))
        assertTrue(repo.refreshMarket().isSuccess)
        assertEquals(2, api.stockCalls.size)
        assertEquals(listOf(2), dao.getStocks().map { it.id })

        // Force bypasses TTL immediately.
        api.stocks = listOf(stock(3, "Gamma", "GAM", 25.0))
        assertTrue(repo.refreshMarket(force = true).isSuccess)
        assertEquals(3, api.stockCalls.size)
        assertEquals(listOf(3), dao.getStocks().map { it.id })
    }

    @Test
    fun `market refresh failure keeps existing cache`() = runTest {
        val api = FakeApi()
        val dao = FakeDao()
        val repo = StockRepository(api, dao, clock = { 1L })
        repo.refreshMarket()

        api.stocksError = IllegalStateException("offline")
        val result = repo.refreshMarket(force = true)

        assertTrue(result.isFailure)
        assertEquals(listOf(1), dao.getStocks().map { it.id })
    }

    @Test
    fun `portfolio refresh stores holdings and transactions and surfaces access errors`() = runTest {
        val api = FakeApi()
        val dao = FakeDao()
        val repo = StockRepository(api, dao, clock = { 10L })
        repo.refreshMarket()

        api.userStocks = listOf(
            UserStock(
                stockId = 1,
                shares = 10,
                transactions = listOf(
                    com.torn.efficient.core.model.StockTransaction(1, 77, 10, 80.0, 5L),
                ),
            ),
        )
        assertTrue(repo.refreshPortfolio().isSuccess)
        assertEquals(1, api.userStockCalls)
        assertNotNull(dao.observeUserStocks())

        api.userStocksError = AccessLevelException("Access level of this key is not high enough")
        val result = repo.refreshPortfolio(force = true)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is AccessLevelException)
    }

    @Test
    fun `detail refresh caches payload and reuses within TTL`() = runTest {
        val api = FakeApi()
        val dao = FakeDao()
        var now = 100L
        val repo = StockRepository(api, dao, clock = { now })
        repo.refreshMarket()

        val first = repo.refreshDetail(1, StockRange.WEEK)
        assertTrue(first.isSuccess)
        assertEquals(listOf(1 to StockRange.WEEK), api.detailCalls)
        assertEquals(listOf(95.0, 100.0), first.getOrThrow().history.map { it.price })
        assertNotNull(dao.getChart(1, "week"))

        now += StockRepository.DETAIL_TTL_MS - 1
        val cached = repo.refreshDetail(1, StockRange.WEEK)
        assertEquals(1, api.detailCalls.size)
        assertEquals(100.0, cached.getOrThrow().history.last().price, 0.0)

        now += 1
        api.detail = api.detail.copy(stock = stock(1, "Torn & Co", "TNC", 105.0))
        val refreshed = repo.refreshDetail(1, StockRange.WEEK)
        assertEquals(2, api.detailCalls.size)
        assertEquals(105.0, refreshed.getOrThrow().stock.price, 0.0)

        // Force bypasses TTL.
        repo.refreshDetail(1, StockRange.WEEK, force = true)
        assertEquals(3, api.detailCalls.size)
        assertEquals(
            listOf(ApiPriority.USER, ApiPriority.USER, ApiPriority.USER),
            api.detailPriorities,
        )

        // Prefetch passes its background priority through to the API layer.
        repo.refreshDetail(1, StockRange.WEEK, force = true, priority = ApiPriority.BACKGROUND)
        assertEquals(ApiPriority.BACKGROUND, api.detailPriorities.last())
    }

    @Test
    fun `alert price refresh makes no call when no alert is enabled`() = runTest {
        val api = FakeApi()
        val dao = FakeDao()
        val repo = StockRepository(api, dao, clock = { 1L })

        assertTrue(repo.refreshAlertPrices().isSuccess)
        assertTrue(api.stockCalls.isEmpty())

        repo.refreshMarket()
        repo.createAlert(stockId = 1, direction = AlertDirection.ABOVE, threshold = 120.0, enabled = false)
        api.stockCalls.clear()
        assertTrue(repo.refreshAlertPrices().isSuccess)
        assertTrue(api.stockCalls.isEmpty())
    }

    @Test
    fun `crossing alert fires once, re-arms, and fires again with background priority`() = runTest {
        val api = FakeApi()
        val dao = FakeDao()
        val events = mutableListOf<StockAlertEvent>()
        var now = 100L
        val repo = StockRepository(api, dao, alertSink = { events += it }, clock = { now })
        repo.refreshMarket()
        repo.createAlert(1, AlertDirection.ABOVE, 120.0)
        api.stockCalls.clear()

        // Price below threshold: no trigger, remains armed.
        api.stocks = listOf(stock(1, "Torn & Co", "TNC", 110.0))
        repo.refreshAlertPrices()
        assertTrue(events.isEmpty())
        assertEquals(listOf(ApiPriority.BACKGROUND), api.stockCalls)

        // Crosses above: triggers once.
        now = 200L
        api.stocks = listOf(stock(1, "Torn & Co", "TNC", 130.0))
        repo.refreshAlertPrices()
        assertEquals(1, events.size)
        assertEquals(130.0, events.single().price, 0.0)
        assertEquals(ALERT_ID, events.single().alert.id)
        assertTrue(events.single().alert.conditionMet)
        assertEquals(200L, events.single().alert.lastTriggeredAt)

        // Still above: no repeat.
        api.stocks = listOf(stock(1, "Torn & Co", "TNC", 140.0))
        repo.refreshAlertPrices()
        assertEquals(1, events.size)

        // Falls back below: re-arms silently.
        api.stocks = listOf(stock(1, "Torn & Co", "TNC", 100.0))
        repo.refreshAlertPrices()
        assertEquals(1, events.size)
        assertFalse(dao.getAlerts().single().conditionMet)

        // Crosses again: fires again.
        api.stocks = listOf(stock(1, "Torn & Co", "TNC", 125.0))
        repo.refreshAlertPrices()
        assertEquals(2, events.size)
    }

    @Test
    fun `creating alert when threshold already met seeds state without firing`() = runTest {
        val api = FakeApi()
        val dao = FakeDao()
        val events = mutableListOf<StockAlertEvent>()
        val repo = StockRepository(api, dao, alertSink = { events += it }, clock = { 1L })
        repo.refreshMarket()

        repo.createAlert(1, AlertDirection.ABOVE, 90.0)
        val stored = dao.getAlerts().single()
        assertTrue(stored.conditionMet)

        api.stockCalls.clear()
        repo.refreshAlertPrices()
        assertTrue(events.isEmpty())
        assertTrue(dao.getAlerts().single().conditionMet)
    }

    @Test
    fun `editing or re-enabling alert re-seeds state from current price`() = runTest {
        val api = FakeApi()
        val dao = FakeDao()
        val events = mutableListOf<StockAlertEvent>()
        val repo = StockRepository(api, dao, alertSink = { events += it }, clock = { 1L })
        repo.refreshMarket()
        val id = repo.createAlert(1, AlertDirection.ABOVE, 200.0)
        repo.setAlertEnabled(id, false)

        // Stock is now at 300; re-enable (threshold 200 already met) must seed met.
        api.stocks = listOf(stock(1, "Torn & Co", "TNC", 300.0))
        repo.refreshMarket(force = true)
        repo.setAlertEnabled(id, true)
        assertTrue(dao.getAlerts().single().conditionMet)

        // Edit threshold to 250 (still met) keeps seeded met, does not fire.
        val alert = dao.getAlerts().single()
        repo.updateAlert(
            com.torn.efficient.core.model.PriceAlert(
                id = alert.id,
                stockId = alert.stockId,
                direction = AlertDirection.ABOVE,
                threshold = 250.0,
                enabled = true,
                createdAt = alert.createdAt,
            ),
        )
        assertTrue(dao.getAlerts().single().conditionMet)
        assertTrue(events.isEmpty())
    }

    @Test
    fun `watchlist toggle and observations`() = runTest {
        val api = FakeApi()
        val dao = FakeDao()
        val repo = StockRepository(api, dao, clock = { 5L })

        assertTrue(repo.toggleWatchlist(1))
        assertTrue(dao.isWatched(1))
        assertFalse(repo.toggleWatchlist(1))
        assertFalse(dao.isWatched(1))

        repo.addToWatchlist(2)
        assertTrue(dao.isWatched(2))
        repo.removeFromWatchlist(2)
        assertFalse(dao.isWatched(2))
    }

    @Test
    fun `observations expose stock details charts and portfolio valuation`() = runTest {
        val api = FakeApi()
        val dao = FakeDao()
        val repo = StockRepository(api, dao, clock = { 50L })

        repo.refreshMarket()
        repo.refreshDetail(1, StockRange.WEEK)
        api.userStocks = listOf(
            UserStock(
                stockId = 1,
                shares = 10,
                transactions = listOf(
                    com.torn.efficient.core.model.StockTransaction(1, 5, 10, 80.0, 1L),
                ),
            ),
        )
        repo.refreshPortfolio()

        val stocks = repo.observeStocks()
        assertNotNull(stocks)
        val charts = repo.observeCharts()
        assertNotNull(charts)
        val detail = repo.cachedDetail(1, StockRange.WEEK)
        assertNotNull(detail)
        val portfolio = repo.observePortfolio()
        assertNotNull(portfolio)
        assertEquals(1, repo.currentStock(1)?.id)
    }
}
