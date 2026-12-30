package com.torn.efficient.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Cached Torn stock market snapshot (latest `/torn/stocks` or detail response). */
@Entity(tableName = "stocks")
data class StockEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val acronym: String,
    val logoUrl: String?,
    val portfolioLogoUrl: String?,
    val price: Double,
    val marketCap: Long,
    val shares: Long,
    val investors: Int,
    val bonusPassive: Boolean,
    val bonusFrequency: Int,
    val bonusRequirement: Long,
    val bonusDescription: String?,
    val updatedAt: Long,
)

/** One row per held stock from `/user/stocks` (requires a Limited key). */
@Entity(tableName = "user_stocks")
data class UserStockEntity(
    @PrimaryKey val stockId: Int,
    val shares: Long,
    val bonusAvailable: Boolean,
    val bonusIncrement: Int,
    val bonusProgress: Int,
    val bonusFrequency: Int,
    val updatedAt: Long,
)

/**
 * Purchase transactions from `/user/stocks`.
 *
 * Composite key `(stockId, transactionId)` keeps the table stable even if a
 * partial payload omits the transaction id (the mapper synthesizes one).
 */
@Entity(tableName = "stock_transactions", primaryKeys = ["stockId", "transactionId"])
data class StockTransactionEntity(
    val stockId: Int,
    val transactionId: Long,
    val shares: Long,
    val price: Double,
    val timestamp: Long,
)

/** Serialized [com.torn.efficient.core.model.StockDetail] for one `(stockId, range)`. */
@Entity(tableName = "stock_chart_cache", primaryKeys = ["stockId", "range"])
data class StockChartCacheEntity(
    val stockId: Int,
    val range: String,
    val fetchedAt: Long,
    val payload: String,
)

/** Locally pinned stocks (Torn has no watchlist API). */
@Entity(tableName = "stock_watchlist")
data class StockWatchlistEntity(
    @PrimaryKey val stockId: Int,
    val addedAt: Long,
)

/** Local price-target alert plus its transition state. */
@Entity(tableName = "stock_alerts")
data class PriceAlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(index = true) val stockId: Int,
    /** [com.torn.efficient.core.model.AlertDirection] name: ABOVE / BELOW. */
    val direction: String,
    val threshold: Double,
    val enabled: Boolean,
    val conditionMet: Boolean,
    val lastTriggeredAt: Long? = null,
    val lastTriggeredPrice: Double? = null,
    val createdAt: Long,
)
