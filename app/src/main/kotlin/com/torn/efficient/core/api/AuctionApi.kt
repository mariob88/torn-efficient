package com.torn.efficient.core.api

import com.torn.efficient.core.model.AuctionCategory
import com.torn.efficient.core.model.AuctionPage

/**
 * Auction House API surface — all reads are routed through the shared
 * [RateGovernor] by [AuctionApiV2] (priority class + coalescing key per call).
 *
 * **Read-only.** No bidding, no creating/ending listings, no write operations.
 */
interface AuctionApi {

    /**
     * Browse the global auction house (`market/auctionhouse`).
     *
     * Ongoing listings are globally cached by Torn for ~15 minutes
     * (`auctionhouse_delay`); complete listings are a sales-history feed.
     *
     * @param cat which side to browse.
     * @param limit page size (Torn max 100, default 20).
     * @param cursor opaque `to` cursor from the previous page's
     *   `_metadata.links.next`; null starts from the beginning.
     */
    suspend fun getAuctionHouse(
        cat: AuctionCategory,
        limit: Int,
        cursor: String? = null,
    ): AuctionPage
}