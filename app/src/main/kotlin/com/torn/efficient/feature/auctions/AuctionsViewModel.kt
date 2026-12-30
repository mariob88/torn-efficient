package com.torn.efficient.feature.auctions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.torn.efficient.core.api.ErrorMessages
import com.torn.efficient.core.data.repo.AuctionsRepository
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.AuctionCategory
import com.torn.efficient.core.model.AuctionItemType
import com.torn.efficient.core.model.AuctionListing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** UI state of the Auction House browser (plan §9 Phase 1). */
data class AuctionsUiState(
    val category: AuctionCategory = AuctionCategory.ONGOING,
    val filters: AuctionFilterState = AuctionFilterState(),
    val sortMode: AuctionSortMode = AuctionSortMode.END_TIME,
    /** Raw listings from all loaded pages (unfiltered). */
    val listings: List<AuctionListing> = emptyList(),
    /** Opaque timestamp cursor for the next page; null = exhausted. */
    val nextCursor: String? = null,
    /** First page / category switch in flight. */
    val isLoading: Boolean = false,
    /** Appending the next page in flight. */
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    /**
     * Ongoing listings are globally cached by Torn for this many seconds
     * (`auctionhouse_delay`, observed 900); drives the staleness banner.
     * Null on the history tab.
     */
    val dataDelayedSeconds: Int? = null,
)

/** State of the per-item price-history sheet (plan §7, Phase 2). */
data class PriceHistoryState(
    val itemId: Long,
    val itemName: String,
    val itemType: AuctionItemType?,
    /** Recorded completed sales, newest first (capped window). */
    val listings: List<AuctionListing> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    /** True when older sales exist beyond the capped window. */
    val hasOlderSales: Boolean = false,
)

/**
 * Auction House browser ViewModel: browse ongoing/complete listings with
 * client-side filters, cursor paging and pull-to-refresh. Read-only — there
 * are no bidding or listing actions.
 */
class AuctionsViewModel(
    private val container: ServiceContainer,
) : ViewModel() {

    private val repo = container.auctionsRepository()

    private val _state = MutableStateFlow(AuctionsUiState())
    val state: StateFlow<AuctionsUiState> = _state

    private val _priceHistory = MutableStateFlow<PriceHistoryState?>(null)
    val priceHistory: StateFlow<PriceHistoryState?> = _priceHistory
    private var historyJob: Job? = null

    private var started = false

    /**
     * Called by the screen on every entry: loads the first page the first time
     * and fixes late sign-in (a ViewModel created before a key existed starts
     * fetching here, like [com.torn.efficient.feature.events.EventsViewModel]).
     */
    fun onScreenOpened() {
        if (!container.settingsRepository().hasKey) return
        if (!started) {
            started = true
            loadFirstPage()
        }
    }

    /** Pull-to-refresh / retry: reload the first page of the current category. */
    fun refresh() {
        if (!container.settingsRepository().hasKey) return
        if (_state.value.isLoading || _state.value.isLoadingMore) return
        loadFirstPage()
    }

    /** Switch between the Ongoing and History tabs; resets paging + filters. */
    fun selectCategory(category: AuctionCategory) {
        if (category == _state.value.category) return
        _state.update {
            it.copy(
                category = category,
                filters = AuctionFilterState(),
                sortMode = AuctionSortMode.END_TIME,
                listings = emptyList(),
                nextCursor = null,
                error = null,
                dataDelayedSeconds = null,
            )
        }
        loadFirstPage()
    }

    /** Append the next page when [AuctionsUiState.nextCursor] is set. */
    fun loadMore() {
        val cursor = _state.value.nextCursor ?: return
        if (_state.value.isLoading || _state.value.isLoadingMore) return
        _state.update { it.copy(isLoadingMore = true, error = null) }
        viewModelScope.launch {
            try {
                val page = repo.getAuctionHouse(
                    cat = _state.value.category,
                    limit = AuctionsRepository.PAGE_SIZE,
                    cursor = cursor,
                )
                _state.update { cur ->
                    // De-duplicate by listing id: a refresh may have moved pages.
                    val seen = cur.listings.mapTo(mutableSetOf()) { it.id }
                    val appended = page.listings.filter { seen.add(it.id) }
                    cur.copy(
                        listings = cur.listings + appended,
                        nextCursor = page.nextCursor,
                        isLoadingMore = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(isLoadingMore = false, error = describe(e)) }
            }
        }
    }

    // --- Filter / sort actions (pure logic in AuctionFilters.kt) ------------

    fun setFilters(transform: (AuctionFilterState) -> AuctionFilterState) {
        _state.update { it.copy(filters = transform(it.filters)) }
    }

    fun clearFilters() {
        _state.update { it.copy(filters = AuctionFilterState()) }
    }

    fun setSortMode(mode: AuctionSortMode) {
        _state.update { it.copy(sortMode = mode) }
    }

    // --- Price history sheet (Phase 2) --------------------------------------

    /** Open the price-history sheet for the tapped listing's item. */
    fun openPriceHistory(listing: AuctionListing) {
        val item = listing.item ?: return
        loadPriceHistory(item.id, item.name, item.type)
    }

    /** Retry the price-history fetch after an error. */
    fun retryPriceHistory() {
        val current = _priceHistory.value ?: return
        loadPriceHistory(current.itemId, current.itemName, current.itemType)
    }

    fun closePriceHistory() {
        historyJob?.cancel()
        historyJob = null
        _priceHistory.value = null
    }

    private fun loadPriceHistory(itemId: Long, itemName: String, itemType: AuctionItemType?) {
        historyJob?.cancel()
        _priceHistory.value = PriceHistoryState(itemId, itemName, itemType)
        historyJob = viewModelScope.launch {
            try {
                val window = loadPriceHistoryWindow(HISTORY_MAX_PAGES) { cursor ->
                    repo.getItemAuctionHistory(
                        itemId = itemId,
                        limit = HISTORY_PAGE_SIZE,
                        cursor = cursor,
                    )
                }
                _priceHistory.value = PriceHistoryState(
                    itemId = itemId,
                    itemName = itemName,
                    itemType = itemType,
                    listings = window.listings,
                    isLoading = false,
                    hasOlderSales = window.hasOlderSales,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _priceHistory.value = PriceHistoryState(
                    itemId = itemId,
                    itemName = itemName,
                    itemType = itemType,
                    isLoading = false,
                    error = describe(e),
                )
            }
        }
    }

    private fun loadFirstPage() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                val page = repo.getAuctionHouse(
                    cat = _state.value.category,
                    limit = AuctionsRepository.PAGE_SIZE,
                )
                _state.update { cur ->
                    cur.copy(
                        listings = page.listings,
                        nextCursor = page.nextCursor,
                        isLoading = false,
                        dataDelayedSeconds = page.delaySeconds,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, error = describe(e)) }
            }
        }
    }

    private fun describe(e: Throwable): String = ErrorMessages.forAuctions(e)

    companion object {
        /** Sales fetched per price-history request (Torn max 100). */
        const val HISTORY_PAGE_SIZE = 100

        /** Pages fetched when the sheet opens (cap: 200 most recent sales). */
        const val HISTORY_MAX_PAGES = 2
    }
}