package com.torn.efficient.feature.market

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.torn.efficient.core.api.AccessLevelException
import com.torn.efficient.core.api.ApiPriority
import com.torn.efficient.core.api.ApiResponseException
import com.torn.efficient.core.api.ErrorMessages
import com.torn.efficient.core.data.RefreshScope
import com.torn.efficient.core.data.repo.StockRepository
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.AlertDirection
import com.torn.efficient.core.model.PriceAlert
import com.torn.efficient.core.model.StockRange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * State holder for the Market tab: observes the cache-first [StockRepository]
 * and drives explicit refreshes (tab entry, pull-to-refresh, return from the
 * Torn browser) and local watchlist/alert actions. No polling timer lives here.
 */
class MarketViewModel(
    private val container: ServiceContainer,
) : ViewModel() {

    private val repo: StockRepository = container.stockRepository()
    private val settings = container.settingsRepository()

    private val _state = MutableStateFlow(MarketUiState(hasKey = settings.hasKey))
    val state: StateFlow<MarketUiState> = _state.asStateFlow()

    private var detailJob: Job? = null
    private var refreshJob: Job? = null
    private var prefetchJob: Job? = null

    init {
        viewModelScope.launch {
            repo.observeStocks().collect { stocks ->
                _state.update { cur ->
                    cur.copy(
                        stocks = stocks,
                        loading = if (stocks.isEmpty()) cur.loading else false,
                        lastUpdatedAt = stocks.maxOfOrNull { it.updatedAt } ?: cur.lastUpdatedAt,
                    )
                }
                if (stocks.isNotEmpty()) startPrefetch()
            }
        }
        viewModelScope.launch {
            repo.observeWatchlist().collect { watch ->
                _state.update { it.copy(watchlist = watch) }
            }
        }
        viewModelScope.launch {
            repo.observeCachedDetails().collect { details ->
                _state.update { it.copy(cachedDetails = details) }
            }
        }
        viewModelScope.launch {
            repo.observeCharts().collect { charts ->
                _state.update { cur ->
                    val detail = cur.detailStockId?.let { id -> charts[id to cur.detailRange] }
                    cur.copy(
                        charts = charts,
                        detail = detail ?: cur.detail,
                        detailLoading = if (detail != null) false else cur.detailLoading,
                    )
                }
            }
        }
        viewModelScope.launch {
            repo.observePortfolio().collect { portfolio ->
                _state.update { it.copy(portfolio = portfolio) }
            }
        }
        viewModelScope.launch {
            repo.observeAlerts().collect { alerts ->
                _state.update { it.copy(alerts = alerts) }
            }
        }
        // Return-refresh after visiting the Torn stock page in the browser.
        viewModelScope.launch {
            container.refreshBus.events
                .filter { it == RefreshScope.STOCKS }
                .collect { refresh(force = true) }
        }
    }

    /** Called on every entry to the Market tab; explicit screen-open refresh. */
    fun onScreenOpened() {
        val hasKey = settings.hasKey
        _state.update { it.copy(hasKey = hasKey) }
        if (!hasKey) {
            _state.update { it.copy(loading = false, refreshing = false) }
            return
        }
        refresh(force = false)
    }

    /**
     * Refresh market and portfolio independently. The market list stays usable
     * when `/user/stocks` returns error 16 (Limited key required).
     */
    fun refresh(force: Boolean = false) {
        if (!settings.hasKey) {
            _state.update { it.copy(hasKey = false, loading = false) }
            return
        }
        if (_state.value.refreshing) return
        startPrefetch()
        _state.update { it.copy(refreshing = true, marketError = null, portfolioError = null) }
        refreshJob = viewModelScope.launch {
            val market = repo.refreshMarket(force)
            market.onFailure { e ->
                if (e is CancellationException) throw e
                _state.update { it.copy(marketError = ErrorMessages.forRefresh(e)) }
            }
            val portfolio = repo.refreshPortfolio(force)
            portfolio.onSuccess {
                _state.update { it.copy(portfolioLimited = false, portfolioError = null) }
            }.onFailure { e ->
                if (e is CancellationException) throw e
                _state.update { cur ->
                    if (e is AccessLevelException) {
                        cur.copy(portfolioLimited = true, portfolioError = null)
                    } else {
                        cur.copy(portfolioError = ErrorMessages.forRefresh(e))
                    }
                }
            }
            _state.update { it.copy(refreshing = false, loading = false) }
            startPrefetch()
        }
    }

    /**
     * Progressive list-sparkline prefetch: fills missing weekly detail caches
     * one stock at a time in the background, watchlist first then descending
     * price. Calls run at [ApiPriority.BACKGROUND] through the rate governor,
     * so they never exceed the shared call budget and yield to user actions.
     * Stops on the first non-per-stock failure (offline, invalid key, limits)
     * and retries on the next Market open/refresh.
     */
    private fun startPrefetch() {
        if (prefetchJob?.isActive == true) return
        if (!settings.hasKey) return
        prefetchJob = viewModelScope.launch {
            val attempted = mutableSetOf<Int>()
            while (true) {
                val cur = _state.value
                if (!cur.hasKey || cur.stocks.isEmpty()) return@launch
                val next = MarketPrefetch.order(cur.stocks, cur.watchlist)
                    .firstOrNull { it.id !in cur.cachedDetails && it.id !in attempted }
                    ?: return@launch
                attempted += next.id
                val result = repo.refreshDetail(
                    stockId = next.id,
                    range = StockRange.WEEK,
                    priority = ApiPriority.BACKGROUND,
                )
                val error = result.exceptionOrNull()
                if (error is CancellationException) throw error
                // A malformed/unknown stock is skipped; anything else (offline,
                // invalid key, limits) ends this prefetch pass.
                if (error != null && error !is ApiResponseException) return@launch
            }
        }
    }

    // --- navigation --------------------------------------------------------

    fun selectSection(section: MarketSection) = _state.update { it.copy(section = section) }

    fun setQuery(query: String) = _state.update { it.copy(query = query) }

    fun setFilter(filter: MarketFilter) = _state.update { it.copy(filter = filter) }

    fun setSort(sort: MarketSort) = _state.update { it.copy(sort = sort) }

    // --- detail ------------------------------------------------------------

    fun openStock(stockId: Int, range: StockRange = StockRange.DEFAULT) {
        if (stockId <= 0) return
        val cached = _state.value.charts[stockId to range]
        _state.update {
            it.copy(
                detailStockId = stockId,
                detailRange = range,
                detail = cached,
                detailLoading = cached == null,
                detailError = null,
            )
        }
        loadDetail(stockId, range, force = false)
    }

    fun closeStock() {
        detailJob?.cancel()
        detailJob = null
        _state.update {
            it.copy(
                detailStockId = null,
                detailRange = StockRange.DEFAULT,
                detail = null,
                detailLoading = false,
                detailError = null,
            )
        }
    }

    fun selectRange(range: StockRange) {
        val stockId = _state.value.detailStockId ?: return
        if (_state.value.detailRange == range && _state.value.detail != null) {
            loadDetail(stockId, range, force = false)
            return
        }
        val cached = _state.value.charts[stockId to range]
        _state.update {
            it.copy(
                detailRange = range,
                detail = cached,
                detailLoading = cached == null,
                detailError = null,
            )
        }
        loadDetail(stockId, range, force = false)
    }

    fun refreshDetail() {
        val id = _state.value.detailStockId ?: return
        loadDetail(id, _state.value.detailRange, force = true)
    }

    private fun loadDetail(stockId: Int, range: StockRange, force: Boolean) {
        detailJob?.cancel()
        if (force || _state.value.detail == null) {
            _state.update { it.copy(detailLoading = it.detail == null || force, detailError = null) }
        }
        detailJob = viewModelScope.launch {
            val result = repo.refreshDetail(stockId, range, force)
            result.onSuccess { detail ->
                _state.update { cur ->
                    if (cur.detailStockId == stockId && cur.detailRange == range) {
                        cur.copy(detail = detail, detailLoading = false, detailError = null)
                    } else {
                        cur
                    }
                }
            }.onFailure { e ->
                if (e is CancellationException) throw e
                _state.update { cur ->
                    if (cur.detailStockId == stockId && cur.detailRange == range) {
                        cur.copy(detailLoading = false, detailError = ErrorMessages.forRefresh(e))
                    } else {
                        cur
                    }
                }
            }
        }
    }

    // --- watchlist ---------------------------------------------------------

    fun toggleWatchlist(stockId: Int) {
        viewModelScope.launch { repo.toggleWatchlist(stockId) }
    }

    // --- alerts ------------------------------------------------------------

    fun createAlert(stockId: Int, direction: AlertDirection, threshold: Double) {
        viewModelScope.launch {
            repo.createAlert(stockId = stockId, direction = direction, threshold = threshold)
        }
    }

    fun updateAlert(alert: PriceAlert, direction: AlertDirection, threshold: Double) {
        viewModelScope.launch {
            repo.updateAlert(alert.copy(direction = direction, threshold = threshold))
        }
    }

    fun deleteAlert(alertId: Long) {
        viewModelScope.launch { repo.deleteAlert(alertId) }
    }

    fun setAlertEnabled(alertId: Long, enabled: Boolean) {
        viewModelScope.launch { repo.setAlertEnabled(alertId, enabled) }
    }
}
