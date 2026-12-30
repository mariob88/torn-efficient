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
     * @param cursor opaque timestamp cursor from the previous page's
     *   `_metadata.links` (ongoing `from` / complete `to`); null = first page.
     */
    suspend fun getAuctionHouse(
        cat: AuctionCategory,
        limit: Int,
        cursor: String? = null,
    ): AuctionPage

    /**
     * Recorded sales history for one item
     * (`market/{itemId}/auctionhouse`, `cat=complete` — most recent first).
     *
     * @param itemId Torn item type id (not the per-instance `uid`).
     * @param limit page size (Torn max 100, default 20).
     * @param cursor opaque `to` cursor from the previous page's
     *   `_metadata.links.prev`; null starts from the newest sales.
     */
    suspend fun getItemAuctionHistory(
        itemId: Long,
        limit: Int,
        cursor: String? = null,
    ): AuctionPage

    /**
     * Your own auction listings (`user/auctionhouse`, sell-side).
     *
     * Requires a Limited/Full/Custom key with sensitive data enabled;
     * otherwise the API rejects the call with [AccessLevelException]. The
     * response omits `seller` (it is always you).
     *
     * @param cat status filter: ongoing or complete.
     * @param limit page size (Torn max 100, default 20).
     * @param cursor opaque timestamp cursor from the previous page; null = first page.
     */
    suspend fun getMyAuctionHouse(
        cat: AuctionCategory,
        limit: Int,
        cursor: String? = null,
    ): AuctionPage
}