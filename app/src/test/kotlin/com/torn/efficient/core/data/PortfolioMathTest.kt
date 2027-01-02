package com.torn.efficient.core.data

import com.torn.efficient.core.model.Stock
import com.torn.efficient.core.model.StockTransaction
import com.torn.efficient.core.model.UserStock
import com.torn.efficient.core.model.UserStockBonus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PortfolioMathTest {

    private fun stock(id: Int, price: Double) = Stock(id = id, name = "S$id", acronym = "S$id", price = price)

    private fun tx(stockId: Int, id: Long, shares: Long, price: Double, timestamp: Long = 0L) =
        StockTransaction(stockId = stockId, transactionId = id, shares = shares, price = price, timestamp = timestamp)

    @Test
    fun `weighted average cost ignores invalid transactions`() {
        val avg = PortfolioMath.weightedAverageCost(
            listOf(
                tx(1, 1, 100, 10.0),
                tx(1, 2, 300, 20.0),
                tx(1, 3, 0, 99.0),
                tx(1, 4, 5, -1.0),
            ),
        )
        assertEquals(17.5, avg!!, 0.0001)
    }

    @Test
    fun `weighted average cost is null without usable transactions`() {
        assertNull(PortfolioMath.weightedAverageCost(emptyList()))
        assertNull(PortfolioMath.weightedAverageCost(listOf(tx(1, 1, 0, 10.0))))
    }

    @Test
    fun `positions value holdings and allocation`() {
        val positions = PortfolioMath.positions(
            stocks = listOf(stock(1, 20.0), stock(2, 10.0)),
            userStocks = listOf(
                UserStock(
                    stockId = 1,
                    shares = 100,
                    transactions = listOf(tx(1, 1, 100, 10.0)),
                    bonus = UserStockBonus(progress = 5, frequency = 10),
                ),
                UserStock(stockId = 2, shares = 100),
                UserStock(stockId = 3, shares = 50), // stock missing from market list
                UserStock(stockId = 1, shares = 0), // filtered out
            ),
            transactions = listOf(tx(1, 1, 100, 10.0)),
        )

        // Sorted by market value descending; allocation relative to total.
        assertEquals(listOf(1, 2, 3), positions.map { it.stockId })
        val p1 = positions[0]
        assertEquals(2000.0, p1.marketValue, 0.0001)
        assertEquals(10.0, p1.averageCost!!, 0.0001)
        assertEquals(1000.0, p1.costBasis!!, 0.0001)
        assertEquals(1000.0, p1.estimatedReturn!!, 0.0001)
        assertEquals(100.0, p1.estimatedReturnPercent!!, 0.0001)
        assertEquals(5, p1.bonus!!.progress)
        assertEquals(2.0 / 3.0 * 100.0, p1.allocationPercent, 0.0001)

        val p2 = positions[1]
        assertEquals(1000.0, p2.marketValue, 0.0001)
        assertNull(p2.averageCost)
        assertNull(p2.estimatedReturn)
        assertEquals(1.0 / 3.0 * 100.0, p2.allocationPercent, 0.0001)

        val p3 = positions[2]
        assertEquals(0.0, p3.marketValue, 0.0)
        assertEquals(0.0, p3.allocationPercent, 0.0)
    }

    @Test
    fun `transactions allow cost basis when user stock omits them`() {
        val positions = PortfolioMath.positions(
            stocks = listOf(stock(1, 12.0)),
            userStocks = listOf(UserStock(stockId = 1, shares = 10)),
            transactions = listOf(tx(1, 1, 10, 8.0)),
        )
        val p = positions.single()
        assertEquals(8.0, p.averageCost!!, 0.0)
        assertEquals(80.0, p.costBasis!!, 0.0)
        assertEquals(40.0, p.estimatedReturn!!, 0.0)
        assertEquals(50.0, p.estimatedReturnPercent!!, 0.0)
    }

    @Test
    fun `summary computes estimated totals only for positions with cost basis`() {
        val positions = PortfolioMath.positions(
            stocks = listOf(stock(1, 20.0), stock(2, 10.0), stock(3, 5.0)),
            userStocks = listOf(
                UserStock(stockId = 1, shares = 100, transactions = listOf(tx(1, 1, 100, 10.0))),
                UserStock(stockId = 2, shares = 100, transactions = listOf(tx(2, 2, 100, 12.0))),
                UserStock(stockId = 3, shares = 100),
            ),
            transactions = listOf(tx(1, 1, 100, 10.0), tx(2, 2, 100, 12.0)),
        )
        val summary = PortfolioMath.summarize(positions)

        assertEquals(2000.0 + 1000.0 + 500.0, summary.totalValue, 0.0001)
        assertEquals(1000.0 + 1200.0, summary.estimatedCostBasis!!, 0.0001)
        assertEquals(1000.0 - 200.0, summary.estimatedReturn!!, 0.0001)
        assertEquals(800.0 / 2200.0 * 100.0, summary.estimatedReturnPercent!!, 0.0001)
    }

    @Test
    fun `summary without any cost basis leaves return unknown`() {
        val summary = PortfolioMath.summarize(
            listOf(
                com.torn.efficient.core.model.PortfolioPosition(
                    stockId = 1,
                    stock = null,
                    shares = 5,
                    averageCost = null,
                    marketValue = 50.0,
                    costBasis = null,
                    estimatedReturn = null,
                    estimatedReturnPercent = null,
                    allocationPercent = 100.0,
                    bonus = null,
                ),
            ),
        )
        assertEquals(50.0, summary.totalValue, 0.0)
        assertNull(summary.estimatedCostBasis)
        assertNull(summary.estimatedReturn)
        assertNull(summary.estimatedReturnPercent)
    }
}
