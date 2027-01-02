package com.torn.efficient.core.data.repo

import com.torn.efficient.core.api.ApiPriority
import com.torn.efficient.core.api.TornApi
import com.torn.efficient.core.api.TornJson
import com.torn.efficient.core.data.PortfolioMath
import com.torn.efficient.core.data.StockAlertEvaluator
import com.torn.efficient.core.data.db.StockChartCacheEntity
import com.torn.efficient.core.data.db.StockDao
import com.torn.efficient.core.data.db.StockWatchlistEntity
import com.torn.efficient.core.data.mapper.toDomain
import com.torn.efficient.core.data.mapper.toEntity
import com.torn.efficient.core.model.AlertDirection
import com.torn.efficient.core.model.PortfolioSummary
import com.torn.efficient.core.model.PriceAlert
import com.torn.efficient.core.model.Stock
import com.torn.efficient.core.model.StockAlertEvent
import com.torn.efficient.core.model.StockDetail
import com.torn.efficient.core.model.StockRange
import com.torn.efficient.core.model.UserStock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Read-only stock market repository.
 *
 * Room is the source of truth for the UI (cache-first): the screen observes
 * flows and the refresh methods update the cache in the background. Network
 * calls only happen on explicit refresh/entry, detail/range selection and the
 * existing 15-minute background worker when alerts are enabled.
 */
class StockRepository(
    private val api: TornApi,
    private val dao: StockDao,
    /** Called after alerts transition false → true so the app can post notifications. */
    private val alertSink: (List<StockAlertEvent>) -> Unit = {},
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    @Volatile
    private var lastMarketRefreshAt: Long = 0L

    @Volatile
    private var lastPortfolioRefreshAt: Long = 0L

    // --- observations ------------------------------------------------------

    fun observeStocks(): Flow<List<Stock>> =
        dao.observeStocks().map { list -> list.map { it.toDomain() } }

    fun observeWatchlist(): Flow<Set<Int>> =
        dao.observeWatchlist().map { list -> list.map { it.stockId }.toSet() }

    fun observeAlerts(): Flow<List<PriceAlert>> =
        dao.observeAlerts().map { list -> list.map { it.toDomain() } }

    /**
     * Cached chart details keyed by stock id. Used by the market list for the
     * optional cached change chip / sparkline (no per-row API calls).
     */
    fun observeCachedDetails(): Flow<Map<Int, StockDetail>> =
        dao.observeChartCaches().map { caches ->
            caches
                .mapNotNull { cache -> decodeDetail(cache)?.let { cache to it } }
                .groupBy { it.first.stockId }
                .mapValues { (_, rows) -> rows.maxByOrNull { it.first.fetchedAt }!!.second }
        }

    /** Cached detail for one `(stockId, range)`; emits immediately from Room. */
    fun observeChart(stockId: Int, range: StockRange): Flow<StockDetail?> =
        dao.observeChart(stockId, range.apiValue).map { cache -> cache?.let(::decodeDetail) }

    /** Cached detail for the market list across all ranges. */
    fun observeCharts(): Flow<Map<Pair<Int, StockRange>, StockDetail>> =
        dao.observeChartCaches().map { caches ->
            caches.mapNotNull { cache ->
                val detail = decodeDetail(cache) ?: return@mapNotNull null
                val range = StockRange.fromApiValue(cache.range) ?: return@mapNotNull null
                (cache.stockId to range) to detail
            }.toMap()
        }

    /** Combined holdings valuation, recomputed whenever market or portfolio data changes. */
    fun observePortfolio(): Flow<PortfolioSummary> =
        combine(
            dao.observeStocks(),
            dao.observeUserStocks(),
            dao.observeTransactions(),
        ) { stocks, userStocks, transactions ->
            val positions = PortfolioMath.positions(
                stocks = stocks.map { it.toDomain() },
                userStocks = userStocks.map { it.toDomain() },
                transactions = transactions.map { it.toDomain() },
            )
            PortfolioMath.summarize(positions)
        }

    suspend fun currentStock(stockId: Int): Stock? = dao.getStock(stockId)?.toDomain()

    suspend fun cachedDetail(stockId: Int, range: StockRange): StockDetail? =
        dao.getChart(stockId, range.apiValue)?.let(::decodeDetail)

    // --- market / portfolio refresh ---------------------------------------

    /**
     * Refresh the market snapshot. Cache younger than [MARKET_TTL_MS] is reused
     * unless [force] (pull-to-refresh or return from the Torn browser).
     */
    suspend fun refreshMarket(force: Boolean = false): Result<Unit> = runCatching {
        val now = clock()
        if (!force && lastMarketRefreshAt > 0L && now - lastMarketRefreshAt < MARKET_TTL_MS) {
            return@runCatching
        }
        val stocks = api.getStocks(ApiPriority.USER)
        dao.replaceStocks(stocks.map { it.toEntity() }, stocks.map { it.id })
        lastMarketRefreshAt = now
        evaluateAlerts(stocks.associate { it.id to it.price }, now)
    }

    /**
     * Refresh the user's holdings (`user/stocks`, needs a Limited key).
     * Access-level failures are surfaced through the returned [Result] so the
     * caller can show the dedicated "Limited key required" state while the
     * market list keeps working.
     */
    suspend fun refreshPortfolio(force: Boolean = false): Result<Unit> = runCatching {
        val now = clock()
        if (!force && lastPortfolioRefreshAt > 0L && now - lastPortfolioRefreshAt < MARKET_TTL_MS) {
            return@runCatching
        }
        val holdings = api.getUserStocks()
        val userStocks = holdings.map { it.toEntity() }
        val transactions = holdings.flatMap { holding ->
            holding.transactions.map { it.toEntity() }
        }
        dao.replacePortfolio(userStocks, transactions)
        lastPortfolioRefreshAt = now
    }

    /**
     * Fetch one stock detail + chart for [range]. Uses the cached payload for
     * [DETAIL_TTL_MS] unless [force]. The detail response also updates the
     * stock row (price/market) and evaluates alerts for the fresh price.
     */
    suspend fun refreshDetail(
        stockId: Int,
        range: StockRange,
        force: Boolean = false,
        priority: ApiPriority = ApiPriority.USER,
    ): Result<StockDetail> = runCatching {
        val now = clock()
        if (!force) {
            val cached = dao.getChart(stockId, range.apiValue)
            if (cached != null && now - cached.fetchedAt < DETAIL_TTL_MS) {
                decodeDetail(cached)?.let { return@runCatching it }
            }
        }
        val detail = api.getStockDetail(stockId, range, priority)
        dao.upsertStocks(listOf(detail.stock.toEntity()))
        dao.upsertChart(
            StockChartCacheEntity(
                stockId = stockId,
                range = range.apiValue,
                fetchedAt = now,
                payload = TornJson.encodeToString(StockDetail.serializer(), detail),
            ),
        )
        evaluateAlerts(mapOf(stockId to detail.stock.price), now)
        detail
    }

    /**
     * Background price-alert check piggybacked on the existing 15-minute
     * WorkManager refresh. Does **no** network call when no alert is enabled;
     * otherwise one BACKGROUND `/torn/stocks` call updates the cache and
     * evaluates transitions.
     */
    suspend fun refreshAlertPrices(): Result<Unit> = runCatching {
        if (dao.getEnabledAlerts().isEmpty()) return@runCatching
        val now = clock()
        val stocks = api.getStocks(ApiPriority.BACKGROUND)
        dao.replaceStocks(stocks.map { it.toEntity() }, stocks.map { it.id })
        lastMarketRefreshAt = now
        evaluateAlerts(stocks.associate { it.id to it.price }, now)
    }

    // --- watchlist ---------------------------------------------------------

    suspend fun addToWatchlist(stockId: Int) {
        dao.upsertWatchlist(StockWatchlistEntity(stockId = stockId, addedAt = clock()))
    }

    suspend fun removeFromWatchlist(stockId: Int) {
        dao.deleteWatchlist(stockId)
    }

    /** Toggle the watchlist pin; returns the new state (true = watched). */
    suspend fun toggleWatchlist(stockId: Int): Boolean {
        return if (dao.isWatched(stockId)) {
            dao.deleteWatchlist(stockId)
            false
        } else {
            dao.upsertWatchlist(StockWatchlistEntity(stockId = stockId, addedAt = clock()))
            true
        }
    }

    // --- alerts ------------------------------------------------------------

    /**
     * Create a price alert. The initial transition state is seeded from the
     * cached current price so an already-satisfied threshold does **not** fire
     * immediately; it fires only after the condition clears and crosses again.
     */
    suspend fun createAlert(
        stockId: Int,
        direction: AlertDirection,
        threshold: Double,
        enabled: Boolean = true,
    ): Long {
        val currentPrice = dao.getStock(stockId)?.price
        val conditionMet = currentPrice != null &&
            StockAlertEvaluator.isMet(currentPrice, direction, threshold)
        return dao.insertAlert(
            PriceAlert(
                stockId = stockId,
                direction = direction,
                threshold = threshold,
                enabled = enabled,
                conditionMet = conditionMet,
                createdAt = clock(),
            ).toEntity(),
        )
    }

    /**
     * Edit an alert (direction/threshold). Re-seeds the transition state from
     * the current price so an edit cannot fire immediately.
     */
    suspend fun updateAlert(alert: PriceAlert) {
        val currentPrice = dao.getStock(alert.stockId)?.price
        val conditionMet = if (currentPrice != null) {
            StockAlertEvaluator.isMet(currentPrice, alert.direction, alert.threshold)
        } else {
            alert.conditionMet
        }
        dao.updateAlert(alert.copy(conditionMet = conditionMet).toEntity())
    }

    suspend fun deleteAlert(alertId: Long) = dao.deleteAlert(alertId)

    /**
     * Enable/disable an alert. Enabling re-seeds the transition state from the
     * current price so re-enabling an already-satisfied alert does not fire.
     */
    suspend fun setAlertEnabled(alertId: Long, enabled: Boolean) {
        val existing = dao.getAlerts().firstOrNull { it.id == alertId }?.toDomain() ?: return
        val currentPrice = dao.getStock(existing.stockId)?.price
        val conditionMet = if (enabled && currentPrice != null) {
            StockAlertEvaluator.isMet(currentPrice, existing.direction, existing.threshold)
        } else {
            existing.conditionMet
        }
        dao.updateAlert(existing.copy(enabled = enabled, conditionMet = conditionMet).toEntity())
    }

    // --- internals ---------------------------------------------------------

    private suspend fun evaluateAlerts(prices: Map<Int, Double>, nowMs: Long) {
        if (prices.isEmpty()) return
        val alerts = dao.getEnabledAlerts().map { it.toDomain() }
        if (alerts.isEmpty()) return
        val result = StockAlertEvaluator.evaluate(alerts, prices, nowMs)
        result.updated.forEach { dao.updateAlert(it.toEntity()) }
        if (result.triggered.isEmpty()) return
        val stocksById = dao.getStocks().associate { it.id to it.toDomain() }
        val events = result.triggered.mapNotNull { triggered ->
            val stock = stocksById[triggered.alert.stockId] ?: return@mapNotNull null
            StockAlertEvent(
                alert = triggered.alert,
                stock = stock,
                price = triggered.price,
            )
        }
        if (events.isNotEmpty()) alertSink(events)
    }

    private fun decodeDetail(cache: StockChartCacheEntity): StockDetail? =
        runCatching { TornJson.decodeFromString(StockDetail.serializer(), cache.payload) }.getOrNull()

    companion object {
        const val MARKET_TTL_MS = 60_000L
        const val DETAIL_TTL_MS = 5 * 60_000L
    }
}
