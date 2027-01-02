package com.torn.efficient.core.api.model

import kotlinx.serialization.Serializable

/**
 * Torn API v2 stock-market models.
 *
 * `GET /v2/torn/stocks` returns `{ "stocks": [ ... ] }`.
 * `GET /v2/torn/{id}/stocks?cat=...` returns `{ "stocks": { ... } }` — the same
 * stock object with an extra `chart` block. Every field is optional/defaulted
 * so a silent Torn shape change never crashes decode.
 */
@Serializable
data class StocksResponseDto(
    val stocks: List<StockDto>? = null,
)

@Serializable
data class StockDetailResponseDto(
    val stocks: StockDto? = null,
)

@Serializable
data class StockDto(
    val id: Int? = null,
    val name: String? = null,
    val acronym: String? = null,
    val images: StockImagesDto? = null,
    val market: StockMarketDto? = null,
    val bonus: StockBonusDto? = null,
    val chart: StockChartDto? = null,
)

@Serializable
data class StockImagesDto(
    val logo: String? = null,
    val full: String? = null,
)

@Serializable
data class StockMarketDto(
    val price: Double? = null,
    val cap: Long? = null,
    val shares: Long? = null,
    val investors: Int? = null,
)

@Serializable
data class StockBonusDto(
    val passive: Boolean? = null,
    val frequency: Int? = null,
    val requirement: Long? = null,
    val description: String? = null,
)

@Serializable
data class StockChartDto(
    val performance: StockPerformanceSetDto? = null,
    val history: List<StockHistoryPointDto>? = null,
)

@Serializable
data class StockPerformanceSetDto(
    val last_hour: StockPerformanceDto? = null,
    val last_day: StockPerformanceDto? = null,
    val last_week: StockPerformanceDto? = null,
    val last_month: StockPerformanceDto? = null,
    val last_year: StockPerformanceDto? = null,
    val all_time: StockPerformanceDto? = null,
)

@Serializable
data class StockPerformanceDto(
    val change: Double? = null,
    val change_percentage: Double? = null,
    val start: Double? = null,
    val end: Double? = null,
    val high: Double? = null,
    val low: Double? = null,
)

@Serializable
data class StockHistoryPointDto(
    val timestamp: Long? = null,
    val price: Double? = null,
    val change: Double? = null,
)

@Serializable
data class UserStocksResponseDto(
    val stocks: List<UserStockDto>? = null,
)

@Serializable
data class UserStockDto(
    val id: Int? = null,
    val shares: Long? = null,
    val transactions: List<StockTransactionDto>? = null,
    val bonus: UserStockBonusDto? = null,
)

@Serializable
data class StockTransactionDto(
    val id: Long? = null,
    val shares: Long? = null,
    val price: Double? = null,
    val timestamp: Long? = null,
)

@Serializable
data class UserStockBonusDto(
    val available: Boolean? = null,
    val increment: Int? = null,
    val progress: Int? = null,
    val frequency: Int? = null,
)
