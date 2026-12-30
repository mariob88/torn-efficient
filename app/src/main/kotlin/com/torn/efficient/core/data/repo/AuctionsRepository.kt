package com.torn.efficient.core.data.repo

import com.torn.efficient.core.api.AuctionApi
import com.torn.efficient.core.api.AuctionApiV2
import com.torn.efficient.core.api.RateGovernor
import com.torn.efficient.core.api.TornRequester
import com.torn.efficient.core.model.AuctionCategory
import com.torn.efficient.core.model.AuctionPage

/**
 * Auction House repository — the single access point for auction data.
 *
 * Delegates directly to [AuctionApi]; nothing is cached locally (auction data
 * is high-churn and server-cached — the ongoing set is globally cached by Torn
 * for ~15 minutes, so persisting it would mostly store stale listings). All
 * requests are paced by the shared [RateGovernor] through [TornRequester].
 */
class AuctionsRepository(
    private val auctionApi: AuctionApi,
) {

    /**
     * Browse the global auction house.
     *
     * @param cat which side to browse (ongoing listings / sales history).
     * @param limit page size (Torn max 100).
     * @param cursor opaque `to` cursor from the previous page; null = first page.
     */
    suspend fun getAuctionHouse(
        cat: AuctionCategory,
        limit: Int = PAGE_SIZE,
        cursor: String? = null,
    ): AuctionPage = auctionApi.getAuctionHouse(cat, limit, cursor)

    /**
     * Recorded sales history for one item (most recent sales first).
     *
     * @param itemId Torn item type id (not the per-instance `uid`).
     * @param limit page size (Torn max 100).
     * @param cursor opaque `to` cursor from the previous page; null = newest sales.
     */
    suspend fun getItemAuctionHistory(
        itemId: Long,
        limit: Int = PAGE_SIZE,
        cursor: String? = null,
    ): AuctionPage = auctionApi.getItemAuctionHistory(itemId, limit, cursor)

    /**
     * Your own auction listings (sell-side; ongoing or complete status).
     * Requires a Limited/Full/Custom key with sensitive data access.
     *
     * @param cat status filter (ongoing / complete).
     * @param limit page size (Torn max 100).
     * @param cursor opaque cursor from the previous page; null = first page.
     */
    suspend fun getMyAuctionHouse(
        cat: AuctionCategory,
        limit: Int = PAGE_SIZE,
        cursor: String? = null,
    ): AuctionPage = auctionApi.getMyAuctionHouse(cat, limit, cursor)

    companion object {
        /** Page size for the browse flow (Torn max is 100). */
        const val PAGE_SIZE = 50

        /**
         * Factory for creating an AuctionsRepository with the correct
         * dependencies. Called from [com.torn.efficient.core.di.ServiceContainer].
         *
         * @param governor shared rate governor; production passes the container's
         *   instance, tests may omit it (null = ungoverned mock transport).
         */
        fun create(
            keyProvider: suspend () -> String?,
            defaultClient: () -> io.ktor.client.HttpClient,
            governor: RateGovernor? = null,
        ): AuctionsRepository {
            val requester = TornRequester(keyProvider, defaultClient(), governor)
            return AuctionsRepository(AuctionApiV2(requester))
        }
    }
}