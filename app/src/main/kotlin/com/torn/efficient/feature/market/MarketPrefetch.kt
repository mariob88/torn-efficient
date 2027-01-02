package com.torn.efficient.feature.market

import com.torn.efficient.core.model.Stock

/**
 * Ordering for the progressive list-sparkline prefetch: watchlist stocks
 * first, then the rest by descending price (the market list's default sort).
 */
object MarketPrefetch {

    fun order(stocks: List<Stock>, watchlist: Set<Int>): List<Stock> =
        stocks.sortedWith(
            compareBy<Stock> { if (it.id in watchlist) 0 else 1 }
                .thenByDescending { it.price }
                .thenBy { it.name.lowercase() }
                .thenBy { it.id },
        )
}
