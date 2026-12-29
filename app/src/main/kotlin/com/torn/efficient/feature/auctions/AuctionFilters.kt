package com.torn.efficient.feature.auctions

import com.torn.efficient.core.model.AuctionCategory
import com.torn.efficient.core.model.AuctionItemType
import com.torn.efficient.core.model.AuctionListing
import com.torn.efficient.core.model.AuctionRarity
import com.torn.efficient.core.model.AuctionUniqueItem

/**
 * Client-side filter + sort state for the Auction House browser.
 *
 * Torn only offers server-side `cat` and time windows; everything else runs
 * over the pages already loaded (plan §6). All the matching/sorting logic
 * lives in the pure functions of this file so it is unit-testable without
 * Android or network.
 */

/** UI-level filter state; [applyAuctionFilters] turns it into a result list. */
data class AuctionFilterState(
    /** Item type chip; null = any type. */
    val type: AuctionItemType? = null,
    /** Rarity of unique items; null = any (common items only pass when null). */
    val rarity: AuctionRarity? = null,
    /** Whole-listing price bounds (TC); null = unbounded. */
    val minPrice: Long? = null,
    val maxPrice: Long? = null,
    /** Minimum bid count (0 = any). */
    val minBids: Int = 0,
    /** Substring match on the item name (case-insensitive). */
    val nameQuery: String = "",
    /** Substring match on the seller name (case-insensitive). */
    val sellerQuery: String = "",
    /** End-time window relative to now; semantics depend on [AuctionCategory]. */
    val timeWindow: AuctionTimeWindow = AuctionTimeWindow.ANY,
) {
    /** True when no filter narrows the list (drives the "clear filters" action). */
    val isEmpty: Boolean
        get() = type == null &&
            rarity == null &&
            minPrice == null &&
            maxPrice == null &&
            minBids == 0 &&
            nameQuery.isBlank() &&
            sellerQuery.isBlank() &&
            timeWindow == AuctionTimeWindow.ANY

    /** Number of active filters — drives the badge on the Filters button. */
    val activeCount: Int
        get() = buildList {
            if (type != null) add(1)
            if (rarity != null) add(1)
            if (minPrice != null) add(1)
            if (maxPrice != null) add(1)
            if (minBids > 0) add(1)
            if (nameQuery.isNotBlank()) add(1)
            if (sellerQuery.isNotBlank()) add(1)
            if (timeWindow != AuctionTimeWindow.ANY) add(1)
        }.size
}

/**
 * End-time window filter. For ongoing listings it means "ending within this
 * window from now"; for history, "ended within this window into the past".
 */
enum class AuctionTimeWindow(val label: String, val seconds: Long) {
    ANY("Any", 0L),
    HOURS_2("≤ 2h", 7_200L),
    HOURS_24("≤ 24h", 86_400L),
    DAYS_7("≤ 7d", 604_800L),
}

/** Client-side sort orders (plan §6 "Sorts"). */
enum class AuctionSortMode(val label: String) {
    /** Ongoing: soonest ending first; history: most recent first. */
    END_TIME("End time"),
    PRICE_DESC("Price ↓"),
    PRICE_ASC("Price ↑"),
    BIDS("Bids ↓"),
    QUALITY("Quality ↓"),
    DAMAGE("Damage ↓"),
    ACCURACY("Accuracy ↓"),
    ARMOR("Armor ↓"),
}

/**
 * Apply [filters] to the loaded [listings]. Pure: no I/O, no state — the
 * caller ([AuctionsViewModel]) re-runs it whenever listings or filters change.
 *
 * @param category decides the time-window semantics (see [AuctionTimeWindow]).
 * @param nowSeconds current UNIX time; injected for testability.
 */
internal fun applyAuctionFilters(
    listings: List<AuctionListing>,
    filters: AuctionFilterState,
    category: AuctionCategory,
    nowSeconds: Long,
): List<AuctionListing> {
    if (filters.isEmpty) return listings
    val nameQuery = filters.nameQuery.trim().lowercase()
    val sellerQuery = filters.sellerQuery.trim().lowercase()
    return listings.filter { listing ->
        val item = listing.item
        (filters.type == null || item?.type == filters.type) &&
            (filters.rarity == null || (item as? AuctionUniqueItem)?.rarity == filters.rarity) &&
            (filters.minPrice == null || listing.price >= filters.minPrice) &&
            (filters.maxPrice == null || listing.price <= filters.maxPrice) &&
            listing.bids >= filters.minBids &&
            (nameQuery.isEmpty() || item?.name?.lowercase()?.contains(nameQuery) == true) &&
            (sellerQuery.isEmpty() || listing.seller?.name?.lowercase()?.contains(sellerQuery) == true) &&
            matchesTimeWindow(listing.timestamp, category, filters.timeWindow, nowSeconds)
    }
}

/** End-time window match; see [AuctionTimeWindow] for the per-category semantics. */
internal fun matchesTimeWindow(
    timestamp: Long,
    category: AuctionCategory,
    window: AuctionTimeWindow,
    nowSeconds: Long,
): Boolean {
    if (window == AuctionTimeWindow.ANY) return true
    return when (category) {
        // Ongoing: the auction ends within the window from now.
        AuctionCategory.ONGOING -> timestamp <= nowSeconds + window.seconds
        // History: the auction ended within the window into the past.
        AuctionCategory.COMPLETE -> timestamp >= nowSeconds - window.seconds
    }
}

/**
 * Sort [listings] by [mode]. Stat-based orders put items without the stat
 * (stackables, uniques without stats) last. Sorts are stable, so equal keys
 * keep the API order.
 */
internal fun sortAuctions(
    listings: List<AuctionListing>,
    mode: AuctionSortMode,
    category: AuctionCategory,
): List<AuctionListing> = when (mode) {
    AuctionSortMode.END_TIME -> when (category) {
        // Soonest ending first.
        AuctionCategory.ONGOING -> listings.sortedBy { it.timestamp }
        // Most recent first.
        AuctionCategory.COMPLETE -> listings.sortedByDescending { it.timestamp }
    }

    AuctionSortMode.PRICE_DESC -> listings.sortedByDescending { it.price.toLong() }
    AuctionSortMode.PRICE_ASC -> listings.sortedBy { it.price.toLong() }
    AuctionSortMode.BIDS -> listings.sortedByDescending { it.bids }
    AuctionSortMode.QUALITY -> listings.sortedByDescending { it.uniqueStat { it.quality } }
    AuctionSortMode.DAMAGE -> listings.sortedByDescending { it.uniqueStat { it.damage } }
    AuctionSortMode.ACCURACY -> listings.sortedByDescending { it.uniqueStat { it.accuracy } }
    AuctionSortMode.ARMOR -> listings.sortedByDescending { it.uniqueStat { it.armor } }
}

/**
 * Stat of a unique item for the stat sorts; -1.0 when the item is not unique
 * or lacks the stat, so those sort last in the descending orders.
 */
private fun AuctionListing.uniqueStat(selector: (com.torn.efficient.core.model.AuctionItemStats) -> Double?): Double =
    (item as? AuctionUniqueItem)?.stats?.let(selector) ?: -1.0