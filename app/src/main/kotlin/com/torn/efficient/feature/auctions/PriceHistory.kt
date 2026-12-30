package com.torn.efficient.feature.auctions

import com.torn.efficient.core.model.AuctionListing
import com.torn.efficient.core.model.AuctionPage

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
