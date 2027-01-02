package com.torn.efficient.core.model

import kotlinx.serialization.Serializable

/** The six chart/time ranges Torn exposes as `cat=hour|day|week|month|year|full`. */
@Serializable
enum class StockRange(val apiValue: String, val label: String) {
    HOUR("hour", "Hour"),
    DAY("day", "Day"),
    WEEK("week", "Week"),
    MONTH("month", "Month"),
    YEAR("year", "Year"),
    FULL("full", "Full");

    companion object {
        /** The detail screen opens on the one-week view. */
        val DEFAULT = WEEK

        fun fromApiValue(raw: String?): StockRange? =
            entries.firstOrNull { it.apiValue.equals(raw, ignoreCase = true) }
    }
}

@Serializable
data class StockBonus(
    val passive: Boolean = false,
    val frequency: Int = 0,
    /** Shares required to unlock the dividend/bonus. */
    val requirement: Long = 0L,
    val description: String? = null,
) {
    val isMeaningful: Boolean
        get() = description != null || requirement > 0L || frequency > 0 || passive
}

@Serializable
data class Stock(
    val id: Int = 0,
    val name: String = "",
    val acronym: String = "",
    val logoUrl: String? = null,
    val portfolioLogoUrl: String? = null,
    val price: Double = 0.0,
    val marketCap: Long = 0L,
    val shares: Long = 0L,
    val investors: Int = 0,
    val bonus: StockBonus = StockBonus(),
    /** Epoch ms when this snapshot was fetched. */
    val updatedAt: Long = 0L,
)

@Serializable
data class StockPerformance(
    val change: Double = 0.0,
    val changePercentage: Double = 0.0,
    val start: Double = 0.0,
    val end: Double = 0.0,
    val high: Double = 0.0,
    val low: Double = 0.0,
)

@Serializable
data class StockHistoryPoint(
    val timestamp: Long,
    val price: Double,
    val change: Double? = null,
)

/** A stock detail response: the stock plus the chart for one range. */
@Serializable
data class StockDetail(
    val stock: Stock,
    /** All six performance periods returned with every detail call. */
    val performances: Map<StockRange, StockPerformance> = emptyMap(),
    /** History for the requested range, oldest first (API sends newest first). */
    val history: List<StockHistoryPoint> = emptyList(),
) {
    fun performance(range: StockRange): StockPerformance? = performances[range]
}

data class StockTransaction(
    val stockId: Int,
    val transactionId: Long,
    val shares: Long,
    val price: Double,
    val timestamp: Long,
)

data class UserStockBonus(
    val available: Boolean = false,
    val increment: Int = 0,
    val progress: Int = 0,
    val frequency: Int = 0,
)

data class UserStock(
    val stockId: Int,
    val shares: Long,
    val transactions: List<StockTransaction> = emptyList(),
    val bonus: UserStockBonus? = null,
    val updatedAt: Long = 0L,
)

data class PortfolioPosition(
    val stockId: Int,
    val stock: Stock?,
    val shares: Long,
    /** Weighted average purchase price from exposed transactions; null if unusable. */
    val averageCost: Double?,
    val marketValue: Double,
    val costBasis: Double?,
    val estimatedReturn: Double?,
    val estimatedReturnPercent: Double?,
    /** Share of the portfolio's total market value, 0..100. */
    val allocationPercent: Double,
    val bonus: UserStockBonus?,
)

data class PortfolioSummary(
    val totalValue: Double,
    val estimatedCostBasis: Double?,
    val estimatedReturn: Double?,
    val estimatedReturnPercent: Double?,
    val positions: List<PortfolioPosition>,
)

enum class AlertDirection(val label: String) {
    ABOVE("Rises above"),
    BELOW("Falls below");

    companion object {
        fun fromRaw(raw: String?): AlertDirection =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ABOVE
    }
}

data class PriceAlert(
    val id: Long = 0L,
    val stockId: Int,
    val direction: AlertDirection,
    val threshold: Double,
    val enabled: Boolean = true,
    /** True while the threshold condition is currently satisfied (transition state). */
    val conditionMet: Boolean = false,
    val lastTriggeredAt: Long? = null,
    val lastTriggeredPrice: Double? = null,
    val createdAt: Long = 0L,
)

/** A price-alert crossing ready to notify. */
data class StockAlertEvent(
    val alert: PriceAlert,
    val stock: Stock,
    val price: Double,
)
