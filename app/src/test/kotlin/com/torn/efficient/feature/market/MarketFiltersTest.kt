package com.torn.efficient.feature.market

import com.torn.efficient.core.model.Stock
import org.junit.Assert.assertEquals
import org.junit.Test

class MarketFiltersTest {

    private fun stock(id: Int, name: String, acronym: String, price: Double, cap: Long, investors: Int) =
        Stock(
            id = id,
            name = name,
            acronym = acronym,
            price = price,
            marketCap = cap,
            investors = investors,
        )

    private val stocks = listOf(
        stock(1, "Torn & Co", "TNC", 1150.0, 32_000_000_000_000L, 30000),
        stock(2, "Beta Bank", "BETA", 50.0, 900_000_000_000L, 5000),
        stock(3, "Alpha Auto", "ALFA", 500.0, 5_000_000_000_000L, 12000),
    )

    @Test
    fun `query matches name or acronym case-insensitively`() {
        val byName = MarketFilters.apply(stocks, emptySet(), "bank", MarketFilter.ALL, MarketSort.NAME)
        assertEquals(listOf(2), byName.map { it.id })

        val byAcronym = MarketFilters.apply(stocks, emptySet(), "tn", MarketFilter.ALL, MarketSort.NAME)
        assertEquals(listOf(1), byAcronym.map { it.id })

        val all = MarketFilters.apply(stocks, emptySet(), "  ", MarketFilter.ALL, MarketSort.NAME)
        assertEquals(3, all.size)
    }

    @Test
    fun `watchlist filter and combined query`() {
        val watched = setOf(1, 3)
        val onlyWatched = MarketFilters.apply(stocks, watched, "", MarketFilter.WATCHLIST, MarketSort.NAME)
        assertEquals(listOf(3, 1), onlyWatched.map { it.id })

        val combined = MarketFilters.apply(stocks, watched, "alp", MarketFilter.WATCHLIST, MarketSort.NAME)
        assertEquals(listOf(3), combined.map { it.id })
    }

    @Test
    fun `sorts by name price market cap and investors`() {
        assertEquals(
            listOf(3, 2, 1),
            MarketFilters.apply(stocks, emptySet(), "", MarketFilter.ALL, MarketSort.NAME).map { it.id },
        )
        assertEquals(
            listOf(1, 3, 2),
            MarketFilters.apply(stocks, emptySet(), "", MarketFilter.ALL, MarketSort.PRICE).map { it.id },
        )
        assertEquals(
            listOf(1, 3, 2),
            MarketFilters.apply(stocks, emptySet(), "", MarketFilter.ALL, MarketSort.MARKET_CAP).map { it.id },
        )
        assertEquals(
            listOf(1, 3, 2),
            MarketFilters.apply(stocks, emptySet(), "", MarketFilter.ALL, MarketSort.INVESTORS).map { it.id },
        )
    }

    @Test
    fun `equal sort keys fall back to name and id`() {
        val tied = listOf(
            stock(5, "Zeta", "Z", 10.0, 100L, 1),
            stock(4, "Alpha", "A", 10.0, 100L, 1),
            stock(6, "Alpha", "A2", 10.0, 100L, 1),
        )
        val sorted = MarketFilters.apply(tied, emptySet(), "", MarketFilter.ALL, MarketSort.PRICE)
        assertEquals(listOf(4, 6, 5), sorted.map { it.id })
    }
}
