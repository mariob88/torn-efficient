package com.torn.efficient.feature.market

import com.torn.efficient.core.model.PortfolioSummary
import com.torn.efficient.core.model.PriceAlert
import com.torn.efficient.core.model.Stock
import com.torn.efficient.core.model.StockDetail
import com.torn.efficient.core.model.StockRange

enum class MarketSection(val label: String) {
    MARKET("Market"),
    PORTFOLIO("Portfolio"),
}

data class MarketUiState(
    val hasKey: Boolean = true,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val stocks: List<Stock> = emptyList(),
    val watchlist: Set<Int> = emptySet(),
    val cachedDetails: Map<Int, StockDetail> = emptyMap(),
    val charts: Map<Pair<Int, StockRange>, StockDetail> = emptyMap(),
    val portfolio: PortfolioSummary = PortfolioSummary(0.0, null, null, null, emptyList()),
    val alerts: List<PriceAlert> = emptyList(),
    val marketError: String? = null,
    val portfolioError: String? = null,
    val portfolioLimited: Boolean = false,
    val lastUpdatedAt: Long? = null,
    val section: MarketSection = MarketSection.MARKET,
    val query: String = "",
    val filter: MarketFilter = MarketFilter.ALL,
    val sort: MarketSort = MarketSort.PRICE,
    val detailStockId: Int? = null,
    val detailRange: StockRange = StockRange.DEFAULT,
    val detail: StockDetail? = null,
    val detailLoading: Boolean = false,
    val detailError: String? = null,
) {
    fun stockById(id: Int): Stock? = stocks.firstOrNull { it.id == id } ?: detail?.stock
}
