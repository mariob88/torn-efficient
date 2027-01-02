package com.torn.efficient.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class StockDao {

    // --- market snapshot ---------------------------------------------------

    @Query("SELECT * FROM stocks ORDER BY name COLLATE NOCASE ASC, id ASC")
    abstract fun observeStocks(): Flow<List<StockEntity>>

    @Query("SELECT * FROM stocks ORDER BY id ASC")
    abstract suspend fun getStocks(): List<StockEntity>

    @Query("SELECT * FROM stocks WHERE id = :id LIMIT 1")
    abstract suspend fun getStock(id: Int): StockEntity?

    @Upsert
    abstract suspend fun upsertStocks(stocks: List<StockEntity>)

    @Query("DELETE FROM stocks WHERE id NOT IN (:ids)")
    abstract suspend fun deleteStocksNotIn(ids: List<Int>)

    @Query("DELETE FROM stocks")
    abstract suspend fun clearStocks()

    @Transaction
    open suspend fun replaceStocks(stocks: List<StockEntity>, ids: List<Int>) {
        upsertStocks(stocks)
        if (ids.isEmpty()) clearStocks() else deleteStocksNotIn(ids)
    }

    // --- portfolio ---------------------------------------------------------

    @Query("SELECT * FROM user_stocks ORDER BY stockId ASC")
    abstract fun observeUserStocks(): Flow<List<UserStockEntity>>

    @Upsert
    abstract suspend fun upsertUserStocks(stocks: List<UserStockEntity>)

    @Query("DELETE FROM user_stocks")
    abstract suspend fun clearUserStocks()

    @Query("SELECT * FROM stock_transactions ORDER BY timestamp DESC")
    abstract fun observeTransactions(): Flow<List<StockTransactionEntity>>

    @Upsert
    abstract suspend fun upsertTransactions(transactions: List<StockTransactionEntity>)

    @Query("DELETE FROM stock_transactions")
    abstract suspend fun clearTransactions()

    @Transaction
    open suspend fun replacePortfolio(
        stocks: List<UserStockEntity>,
        transactions: List<StockTransactionEntity>,
    ) {
        clearUserStocks()
        clearTransactions()
        if (stocks.isNotEmpty()) upsertUserStocks(stocks)
        if (transactions.isNotEmpty()) upsertTransactions(transactions)
    }

    // --- detail chart cache ------------------------------------------------

    @Query("SELECT * FROM stock_chart_cache")
    abstract fun observeChartCaches(): Flow<List<StockChartCacheEntity>>

    @Query("SELECT * FROM stock_chart_cache WHERE stockId = :stockId AND `range` = :range LIMIT 1")
    abstract suspend fun getChart(stockId: Int, range: String): StockChartCacheEntity?

    @Query("SELECT * FROM stock_chart_cache WHERE stockId = :stockId AND `range` = :range LIMIT 1")
    abstract fun observeChart(stockId: Int, range: String): Flow<StockChartCacheEntity?>

    @Upsert
    abstract suspend fun upsertChart(cache: StockChartCacheEntity)

    @Query("DELETE FROM stock_chart_cache")
    abstract suspend fun clearChartCaches()

    // --- watchlist ---------------------------------------------------------

    @Query("SELECT * FROM stock_watchlist ORDER BY addedAt ASC, stockId ASC")
    abstract fun observeWatchlist(): Flow<List<StockWatchlistEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM stock_watchlist WHERE stockId = :stockId)")
    abstract suspend fun isWatched(stockId: Int): Boolean

    @Upsert
    abstract suspend fun upsertWatchlist(item: StockWatchlistEntity)

    @Query("DELETE FROM stock_watchlist WHERE stockId = :stockId")
    abstract suspend fun deleteWatchlist(stockId: Int)

    @Query("DELETE FROM stock_watchlist")
    abstract suspend fun clearWatchlist()

    // --- price alerts ------------------------------------------------------

    @Query("SELECT * FROM stock_alerts ORDER BY createdAt ASC, id ASC")
    abstract fun observeAlerts(): Flow<List<PriceAlertEntity>>

    @Query("SELECT * FROM stock_alerts ORDER BY createdAt ASC, id ASC")
    abstract suspend fun getAlerts(): List<PriceAlertEntity>

    @Query("SELECT * FROM stock_alerts WHERE enabled = 1 ORDER BY createdAt ASC, id ASC")
    abstract suspend fun getEnabledAlerts(): List<PriceAlertEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAlert(alert: PriceAlertEntity): Long

    @Update
    abstract suspend fun updateAlert(alert: PriceAlertEntity)

    @Query("DELETE FROM stock_alerts WHERE id = :id")
    abstract suspend fun deleteAlert(id: Long)

    @Query("DELETE FROM stock_alerts")
    abstract suspend fun clearAlerts()

    // --- purge -------------------------------------------------------------

    @Transaction
    open suspend fun clearAll() {
        clearStocks()
        clearUserStocks()
        clearTransactions()
        clearChartCaches()
        clearWatchlist()
        clearAlerts()
    }
}
