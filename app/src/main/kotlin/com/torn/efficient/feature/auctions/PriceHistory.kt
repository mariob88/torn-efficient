package com.torn.efficient.feature.auctions

import com.torn.efficient.core.model.AuctionListing
import com.torn.efficient.core.model.AuctionPage
import com.torn.efficient.core.model.AuctionUniqueItem

/**
 * Price history (plan §7): pure helpers over the item's completed sales.
 * Kept free of Android/network types so they are unit-testable.
 */

/** Aggregate sale-price stats shown at the top of the price-history sheet. */
data class PriceHistorySummary(
    val count: Int,
    val lowest: Long,
    val highest: Long,
    val average: Long,
)

/**
 * Compute lowest / highest / average sale price over [listings]; null when
 * there are no recorded sales. The average is rounded to the nearest TC.
 */
internal fun summarizePrices(listings: List<AuctionListing>): PriceHistorySummary? {
    if (listings.isEmpty()) return null
    val prices = listings.map { it.price }
    val total = prices.sum()
    return PriceHistorySummary(
        count = prices.size,
        lowest = prices.min(),
        highest = prices.max(),
        average = (total + prices.size / 2) / prices.size,
    )
}

/**
 * Keep the completed sales whose item carries every selected bonus roll:
 * each map entry is `bonus id -> rolled value`. An empty map returns all
 * sales unchanged. Order-insensitive; extra bonuses on a sale are fine.
 */
internal fun filterSalesByBonusValues(
    sales: List<AuctionListing>,
    selected: Map<Int, Int>,
): List<AuctionListing> {
    if (selected.isEmpty()) return sales
    return sales.filter { sale ->
        val bonuses = (sale.item as? AuctionUniqueItem)?.bonuses.orEmpty()
        selected.all { (id, value) ->
            bonuses.any { it.id == id && it.value == value }
        }
    }
}

/**
 * Distinct rolled values present in the window for [bonusId], ascending.
 * [includeValue] (the tapped listing's own roll) is always offered even when
 * no sale in the window matches it.
 */
internal fun availableBonusValues(
    sales: List<AuctionListing>,
    bonusId: Int,
    includeValue: Int? = null,
): List<Int> {
    val values = sortedSetOf<Int>()
    if (includeValue != null) values += includeValue
    sales.forEach { sale ->
        val item = sale.item as? AuctionUniqueItem ?: return@forEach
        item.bonuses.firstOrNull { it.id == bonusId }?.let { values += it.value }
    }
    return values.toList()
}

/** One capped fetch of the item's sale history. */
data class PriceHistoryWindow(
    val listings: List<AuctionListing>,
    /** True when more (older) sales exist beyond the fetched cap. */
    val hasOlderSales: Boolean,
)

/**
 * Fetch up to [maxPages] consecutive pages of [fetchPage] starting from the
 * newest sales, de-duplicating by listing id (the boundary timestamp repeats
 * across pages). Returns the merged sales and whether older sales remain
 * beyond the cap, so the sheet can state its window.
 */
internal suspend fun loadPriceHistoryWindow(
    maxPages: Int,
    fetchPage: suspend (cursor: String?) -> AuctionPage,
): PriceHistoryWindow {
    val sales = mutableListOf<AuctionListing>()
    val seen = mutableSetOf<Long>()
    var cursor: String? = null
    var pages = 0
    while (pages < maxPages) {
        val page = fetchPage(cursor)
        page.listings.filter { seen.add(it.id) }.forEach { sales += it }
        pages++
        cursor = page.nextCursor
        if (cursor == null || page.listings.isEmpty()) {
            cursor = null
            break
        }
    }
    return PriceHistoryWindow(sales, hasOlderSales = cursor != null)
}
