package com.torn.efficient.core.data.mapper

import com.torn.efficient.core.api.model.StockChartDto
import com.torn.efficient.core.api.model.StockDetailResponseDto
import com.torn.efficient.core.api.model.StockDto
import com.torn.efficient.core.api.model.StockHistoryPointDto
import com.torn.efficient.core.api.model.StockPerformanceDto
import com.torn.efficient.core.api.model.StocksResponseDto
import com.torn.efficient.core.api.model.UserStockDto
import com.torn.efficient.core.api.model.UserStocksResponseDto
import com.torn.efficient.core.model.AlertDirection
import com.torn.efficient.core.model.PriceAlert
import com.torn.efficient.core.model.Stock
import com.torn.efficient.core.model.StockBonus
import com.torn.efficient.core.model.StockDetail
import com.torn.efficient.core.model.StockHistoryPoint
import com.torn.efficient.core.model.StockPerformance
import com.torn.efficient.core.model.StockRange
import com.torn.efficient.core.model.StockTransaction
import com.torn.efficient.core.model.UserStock
import com.torn.efficient.core.model.UserStockBonus
import com.torn.efficient.core.data.db.PriceAlertEntity
import com.torn.efficient.core.data.db.StockEntity
import com.torn.efficient.core.data.db.StockTransactionEntity
import com.torn.efficient.core.data.db.UserStockEntity

/**
 * Pure DTO → domain mapping. Lenient: malformed / partial entries are dropped
 * or defaulted instead of throwing, in line with the app's API contract.
 */
fun StocksResponseDto.toDomain(nowMs: Long): List<Stock> =
    stocks.orEmpty().mapNotNull { it.toDomain(nowMs) }

fun StockDetailResponseDto.toDomain(nowMs: Long): StockDetail? =
    stocks?.toDetailDomain(nowMs)

fun StockDto.toDomain(nowMs: Long): Stock? {
    val stockId = id?.takeIf { it > 0 } ?: return null
    val displayName = name?.takeIf { it.isNotBlank() } ?: "Stock #$stockId"
    val ticker = acronym?.takeIf { it.isNotBlank() } ?: displayName.take(3).uppercase()
    val market = market
    val bonus = bonus
    return Stock(
        id = stockId,
        name = displayName,
        acronym = ticker,
        logoUrl = images?.logo?.takeIf { it.isNotBlank() },
        portfolioLogoUrl = images?.full?.takeIf { it.isNotBlank() },
        price = market?.price ?: 0.0,
        marketCap = market?.cap ?: 0L,
        shares = market?.shares ?: 0L,
        investors = market?.investors ?: 0,
        bonus = StockBonus(
            passive = bonus?.passive ?: false,
            frequency = bonus?.frequency ?: 0,
            requirement = bonus?.requirement ?: 0L,
            description = bonus?.description,
        ),
        updatedAt = nowMs,
    )
}

fun StockDto.toDetailDomain(nowMs: Long): StockDetail? {
    val stock = toDomain(nowMs) ?: return null
    return StockDetail(
        stock = stock,
        performances = chart.toPerformances(),
        history = chart?.history.toHistory(),
    )
}

private fun StockChartDto?.toPerformances(): Map<StockRange, StockPerformance> {
    val set = this?.performance ?: return emptyMap()
    val raw = listOf(
        StockRange.HOUR to set.last_hour,
        StockRange.DAY to set.last_day,
        StockRange.WEEK to set.last_week,
        StockRange.MONTH to set.last_month,
        StockRange.YEAR to set.last_year,
        StockRange.FULL to set.all_time,
    )
    return buildMap {
        raw.forEach { (range, dto) ->
            if (dto != null) put(range, dto.toDomain())
        }
    }
}

private fun StockPerformanceDto.toDomain(): StockPerformance = StockPerformance(
    change = change ?: 0.0,
    changePercentage = change_percentage ?: 0.0,
    start = start ?: 0.0,
    end = end ?: 0.0,
    high = high ?: 0.0,
    low = low ?: 0.0,
)

/** Torn sends history newest-first; the chart and scrubber want oldest-first. */
private fun List<StockHistoryPointDto>?.toHistory(): List<StockHistoryPoint> =
    orEmpty()
        .mapNotNull { dto ->
            val timestamp = dto.timestamp ?: return@mapNotNull null
            val price = dto.price ?: return@mapNotNull null
            StockHistoryPoint(timestamp = timestamp, price = price, change = dto.change)
        }
        .sortedBy { it.timestamp }

fun UserStocksResponseDto.toDomain(nowMs: Long): List<UserStock> =
    stocks.orEmpty().mapNotNull { it.toDomain(nowMs) }

fun UserStockDto.toDomain(nowMs: Long): UserStock? {
    val stockId = id?.takeIf { it > 0 } ?: return null
    val transactions = transactions.orEmpty().mapNotNull { tx ->
        val shares = tx.shares?.takeIf { it > 0 } ?: return@mapNotNull null
        val price = tx.price?.takeIf { it >= 0.0 } ?: return@mapNotNull null
        val timestamp = tx.timestamp ?: 0L
        // Real Torn transaction ids are present; synthesize a stable key when
        // an older/partial payload omits one so cost basis still works.
        val txId = tx.id ?: (timestamp * 1_000_000L + shares)
        StockTransaction(
            stockId = stockId,
            transactionId = txId,
            shares = shares,
            price = price,
            timestamp = timestamp,
        )
    }
    return UserStock(
        stockId = stockId,
        shares = shares?.coerceAtLeast(0L) ?: 0L,
        transactions = transactions,
        bonus = bonus?.let {
            UserStockBonus(
                available = it.available ?: false,
                increment = it.increment ?: 0,
                progress = it.progress ?: 0,
                frequency = it.frequency ?: 0,
            )
        },
        updatedAt = nowMs,
    )
}

// --- Room entity ↔ domain ----------------------------------------------------

fun Stock.toEntity(): StockEntity = StockEntity(
    id = id,
    name = name,
    acronym = acronym,
    logoUrl = logoUrl,
    portfolioLogoUrl = portfolioLogoUrl,
    price = price,
    marketCap = marketCap,
    shares = shares,
    investors = investors,
    bonusPassive = bonus.passive,
    bonusFrequency = bonus.frequency,
    bonusRequirement = bonus.requirement,
    bonusDescription = bonus.description,
    updatedAt = updatedAt,
)

fun StockEntity.toDomain(): Stock = Stock(
    id = id,
    name = name,
    acronym = acronym,
    logoUrl = logoUrl,
    portfolioLogoUrl = portfolioLogoUrl,
    price = price,
    marketCap = marketCap,
    shares = shares,
    investors = investors,
    bonus = StockBonus(
        passive = bonusPassive,
        frequency = bonusFrequency,
        requirement = bonusRequirement,
        description = bonusDescription,
    ),
    updatedAt = updatedAt,
)

fun UserStock.toEntity(): UserStockEntity = UserStockEntity(
    stockId = stockId,
    shares = shares,
    bonusAvailable = bonus?.available ?: false,
    bonusIncrement = bonus?.increment ?: 0,
    bonusProgress = bonus?.progress ?: 0,
    bonusFrequency = bonus?.frequency ?: 0,
    updatedAt = updatedAt,
)

fun UserStockEntity.toDomain(): UserStock = UserStock(
    stockId = stockId,
    shares = shares,
    bonus = UserStockBonus(
        available = bonusAvailable,
        increment = bonusIncrement,
        progress = bonusProgress,
        frequency = bonusFrequency,
    ),
    updatedAt = updatedAt,
)

fun StockTransaction.toEntity(): StockTransactionEntity = StockTransactionEntity(
    stockId = stockId,
    transactionId = transactionId,
    shares = shares,
    price = price,
    timestamp = timestamp,
)

fun StockTransactionEntity.toDomain(): StockTransaction = StockTransaction(
    stockId = stockId,
    transactionId = transactionId,
    shares = shares,
    price = price,
    timestamp = timestamp,
)

fun PriceAlert.toEntity(): PriceAlertEntity = PriceAlertEntity(
    id = id,
    stockId = stockId,
    direction = direction.name,
    threshold = threshold,
    enabled = enabled,
    conditionMet = conditionMet,
    lastTriggeredAt = lastTriggeredAt,
    lastTriggeredPrice = lastTriggeredPrice,
    createdAt = createdAt,
)

fun PriceAlertEntity.toDomain(): PriceAlert = PriceAlert(
    id = id,
    stockId = stockId,
    direction = AlertDirection.fromRaw(direction),
    threshold = threshold,
    enabled = enabled,
    conditionMet = conditionMet,
    lastTriggeredAt = lastTriggeredAt,
    lastTriggeredPrice = lastTriggeredPrice,
    createdAt = createdAt,
)
