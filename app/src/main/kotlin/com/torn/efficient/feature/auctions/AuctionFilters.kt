package com.torn.efficient.feature.auctions

import com.torn.efficient.core.model.AuctionCategory
import com.torn.efficient.core.model.AuctionItemType
import com.torn.efficient.core.model.AuctionListing
import com.torn.efficient.core.model.AuctionRarity
import com.torn.efficient.core.model.AuctionUniqueItem
import kotlin.math.ceil
import kotlin.math.max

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
    /** Bonus ids to match (any of them); empty = any. */
    val bonusIds: Set<Int> = emptySet(),
    /** Inclusive damage bounds; null = any. Items without the stat are excluded when set. */
    val damageRange: ClosedFloatingPointRange<Float>? = null,
    /** Inclusive accuracy bounds; null = any. Items without the stat are excluded when set. */
    val accuracyRange: ClosedFloatingPointRange<Float>? = null,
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
            bonusIds.isEmpty() &&
            damageRange == null &&
            accuracyRange == null &&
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
            if (bonusIds.isNotEmpty()) add(1)
            if (damageRange != null) add(1)
            if (accuracyRange != null) add(1)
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
        val unique = item as? AuctionUniqueItem
        val itemBonusIds = unique?.bonuses?.mapTo(mutableSetOf()) { it.id } ?: emptySet()
        (filters.type == null || item?.type == filters.type) &&
            (filters.rarity == null || unique?.rarity == filters.rarity) &&
            (filters.bonusIds.isEmpty() || filters.bonusIds.any { it in itemBonusIds }) &&
            matchesStatRange(unique?.stats?.damage, filters.damageRange) &&
            matchesStatRange(unique?.stats?.accuracy, filters.accuracyRange) &&
            (filters.minPrice == null || listing.price >= filters.minPrice) &&
            (filters.maxPrice == null || listing.price <= filters.maxPrice) &&
            listing.bids >= filters.minBids &&
            (nameQuery.isEmpty() || item?.name?.lowercase()?.contains(nameQuery) == true) &&
            (sellerQuery.isEmpty() || listing.seller?.name?.lowercase()?.contains(sellerQuery) == true) &&
            matchesTimeWindow(listing.timestamp, category, filters.timeWindow, nowSeconds)
    }
}

/** Stat range match: null range = any; otherwise the item must carry the stat inside the range. */
private fun matchesStatRange(value: Double?, range: ClosedFloatingPointRange<Float>?): Boolean =
    range == null || (value != null && value.toFloat() in range)

/** One bonus selectable in the Filters panel (id + display title). */
data class AuctionBonusOption(val id: Int, val title: String)

/** Distinct bonuses present on the loaded unique listings, sorted by title. */
internal fun availableBonuses(listings: List<AuctionListing>): List<AuctionBonusOption> =
    listings.asSequence()
        .mapNotNull { it.item as? AuctionUniqueItem }
        .flatMap { it.bonuses.asSequence() }
        .distinctBy { it.id }
        .map { AuctionBonusOption(it.id, it.title) }
        .sortedBy { it.title.lowercase() }
        .toList()

/** Upper bounds for the damage / accuracy range sliders over the loaded listings. */
data class AuctionStatBounds(
    val damageMax: Float,
    val accuracyMax: Float,
)

/** Slider bounds: the highest loaded stat rounded up to the next 10 (fallback 10). */
internal fun statSliderBounds(listings: List<AuctionListing>): AuctionStatBounds {
    var damage = 0.0
    var accuracy = 0.0
    listings.forEach { listing ->
        val stats = (listing.item as? AuctionUniqueItem)?.stats ?: return@forEach
        stats.damage?.let { damage = max(damage, it) }
        stats.accuracy?.let { accuracy = max(accuracy, it) }
    }
    return AuctionStatBounds(
        damageMax = sliderCeiling(damage),
        accuracyMax = sliderCeiling(accuracy),
    )
}

private fun sliderCeiling(observed: Double): Float =
    max(10f, (ceil(observed / 10.0) * 10.0).toFloat())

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

    AuctionSortMode.PRICE_DESC -> listings.sortedByDescending { it.price }
    AuctionSortMode.PRICE_ASC -> listings.sortedBy { it.price }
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