package com.torn.efficient.feature.market

import com.torn.efficient.core.model.Stock

enum class MarketFilter(val label: String) {
    ALL("All"),
    WATCHLIST("Watchlist"),
}

enum class MarketSort(val label: String) {
    PRICE("Price"),
    NAME("Name"),
    MARKET_CAP("Market cap"),
    INVESTORS("Investors"),
}

/** Pure search / watchlist filter / sort for the market list. */
object MarketFilters {

    fun apply(
        stocks: List<Stock>,
        watchlist: Set<Int>,
        query: String,
        filter: MarketFilter,
        sort: MarketSort,
    ): List<Stock> {
        val q = query.trim().lowercase()
        val filtered = stocks.asSequence()
            .filter { filter != MarketFilter.WATCHLIST || it.id in watchlist }
            .filter { stock ->
                q.isEmpty() ||
                    stock.name.lowercase().contains(q) ||
                    stock.acronym.lowercase().contains(q)
            }
        val byName: Comparator<Stock> = compareBy<Stock> { it.name.lowercase() }.thenBy { it.id }
        val comparator: Comparator<Stock> = when (sort) {
            MarketSort.NAME -> byName
            MarketSort.PRICE -> compareByDescending<Stock> { it.price }.then(byName)
            MarketSort.MARKET_CAP -> compareByDescending<Stock> { it.marketCap }.then(byName)
            MarketSort.INVESTORS -> compareByDescending<Stock> { it.investors }.then(byName)
        }
        return filtered.sortedWith(comparator).toList()
    }
}
