package com.torn.efficient.feature.market

import com.torn.efficient.core.model.Stock
import org.junit.Assert.assertEquals
import org.junit.Test

class MarketPrefetchTest {

    private fun stock(id: Int, name: String, price: Double) = Stock(
        id = id,
        name = name,
        acronym = name.take(3).uppercase(),
        price = price,
    )

    private val stocks = listOf(
        stock(1, "Cheap", 10.0),
        stock(2, "Expensive", 900.0),
        stock(3, "Middle", 100.0),
        stock(4, "Watched Cheap", 5.0),
        stock(5, "Watched Expensive", 500.0),
    )

    @Test
    fun `watchlist stocks come first then remaining by descending price`() {
        val ordered = MarketPrefetch.order(stocks, watchlist = setOf(4, 5))
        assertEquals(listOf(5, 4, 2, 3, 1), ordered.map { it.id })
    }

    @Test
    fun `without watchlist it is pure price order`() {
        val ordered = MarketPrefetch.order(stocks, watchlist = emptySet())
        assertEquals(listOf(2, 5, 3, 1, 4), ordered.map { it.id })
    }

    @Test
    fun `default market sort is price and price is the first pill`() {
        assertEquals(MarketSort.PRICE, MarketUiState().sort)
        assertEquals(MarketSort.PRICE, MarketSort.entries.first())
    }
}
