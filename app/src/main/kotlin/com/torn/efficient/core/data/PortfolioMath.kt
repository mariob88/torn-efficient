package com.torn.efficient.core.data

import com.torn.efficient.core.model.PortfolioPosition
import com.torn.efficient.core.model.PortfolioSummary
import com.torn.efficient.core.model.Stock
import com.torn.efficient.core.model.StockTransaction
import com.torn.efficient.core.model.UserStock

/**
 * Portfolio valuation from the only purchase data Torn exposes
 * (`/user/stocks` transactions). Sells and realized P/L are not available, so
 * cost basis and return are explicitly **estimates**: weighted-average purchase
 * price × current shares.
 */
object PortfolioMath {

    /** Weighted-average purchase price, or null when no usable transaction exists. */
    fun weightedAverageCost(transactions: List<StockTransaction>): Double? {
        var totalShares = 0L
        var totalCost = 0.0
        for (tx in transactions) {
            if (tx.shares <= 0L || tx.price < 0.0 || !tx.price.isFinite()) continue
            totalShares += tx.shares
            totalCost += tx.shares.toDouble() * tx.price
        }
        if (totalShares <= 0L || !totalCost.isFinite()) return null
        return totalCost / totalShares.toDouble()
    }

    fun positions(
        stocks: List<Stock>,
        userStocks: List<UserStock>,
        transactions: List<StockTransaction>,
    ): List<PortfolioPosition> {
        val stocksById = stocks.associateBy { it.id }
        val transactionsByStock = transactions.groupBy { it.stockId }
        val raw = userStocks
            .filter { it.shares > 0L }
            .map { user ->
                val stock = stocksById[user.stockId]
                val price = stock?.price ?: 0.0
                val marketValue = price * user.shares.toDouble()
                val averageCost = weightedAverageCost(transactionsByStock[user.stockId].orEmpty())
                val costBasis = averageCost?.times(user.shares.toDouble())
                val estimatedReturn = costBasis?.let { marketValue - it }
                val estimatedReturnPercent = if (costBasis != null && costBasis > 0.0 && estimatedReturn != null) {
                    estimatedReturn / costBasis * 100.0
                } else {
                    null
                }
                PortfolioPosition(
                    stockId = user.stockId,
                    stock = stock,
                    shares = user.shares,
                    averageCost = averageCost,
                    marketValue = marketValue,
                    costBasis = costBasis,
                    estimatedReturn = estimatedReturn,
                    estimatedReturnPercent = estimatedReturnPercent,
                    allocationPercent = 0.0,
                    bonus = user.bonus,
                )
            }
        val total = raw.sumOf { it.marketValue }
        return raw
            .map { position ->
                position.copy(
                    allocationPercent = if (total > 0.0) position.marketValue / total * 100.0 else 0.0,
                )
            }
            .sortedByDescending { it.marketValue }
    }

    fun summarize(positions: List<PortfolioPosition>): PortfolioSummary {
        val totalValue = positions.sumOf { it.marketValue }
        val withCost = positions.filter { it.costBasis != null && it.estimatedReturn != null }
        val totalCost = if (withCost.isEmpty()) null else withCost.sumOf { it.costBasis!! }
        val totalReturn = if (withCost.isEmpty()) null else withCost.sumOf { it.estimatedReturn!! }
        val totalReturnPercent = if (totalCost != null && totalCost > 0.0 && totalReturn != null) {
            totalReturn / totalCost * 100.0
        } else {
            null
        }
        return PortfolioSummary(
            totalValue = totalValue,
            estimatedCostBasis = totalCost,
            estimatedReturn = totalReturn,
            estimatedReturnPercent = totalReturnPercent,
            positions = positions,
        )
    }
}
