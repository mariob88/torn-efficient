package com.torn.efficient.feature.auctions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.torn.efficient.core.api.AccessLevelException
import com.torn.efficient.core.api.ErrorMessages
import com.torn.efficient.core.data.repo.AuctionsRepository
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.AuctionCategory
import com.torn.efficient.core.model.AuctionItemBonus
import com.torn.efficient.core.model.AuctionItemType
import com.torn.efficient.core.model.AuctionListing
import com.torn.efficient.core.model.AuctionUniqueItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Top-level Auction House tabs: global feed sides plus your own listings. */
enum class AuctionsTab(val label: String) {
    ONGOING("Ongoing"),
    HISTORY("History"),
    MINE("My listings"),
}

/** UI state of the Auction House browser (plan §9 Phase 1). */
data class AuctionsUiState(
    val tab: AuctionsTab = AuctionsTab.ONGOING,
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

/**
 * State of the "My listings" tab (plan Phase 3, `user/auctionhouse`).
 * Kept separate from [AuctionsUiState] because it has its own status filter
 * (ongoing / complete) and access-denied state, independent of the global feed.
 */
data class MyListingsState(
    /** Status filter: ongoing or complete. */
    val category: AuctionCategory = AuctionCategory.ONGOING,
    val listings: List<AuctionListing> = emptyList(),
    /** Opaque timestamp cursor for the next page; null = exhausted. */
    val nextCursor: String? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    /** True when the API rejected the key with an access-level error. */
    val needsAccess: Boolean = false,
    /** True once a first page request completed (success or access denial). */
    val hasLoaded: Boolean = false,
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
    /** Bonuses of the tapped listing (empty for stackables). */
    val bonuses: List<AuctionItemBonus> = emptyList(),
    /**
     * Bonus filters chosen in the sheet: `bonus id -> rolled value`. Empty =
     * all sales; the sheet offers the values present in the loaded window.
     */
    val bonusValueFilter: Map<Int, Int> = emptyMap(),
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

    private val _myListings = MutableStateFlow(MyListingsState())
    val myListings: StateFlow<MyListingsState> = _myListings

    private val _priceHistory = MutableStateFlow<PriceHistoryState?>(null)
    val priceHistory: StateFlow<PriceHistoryState?> = _priceHistory
    private var historyJob: Job? = null

    private var started = false

    /**
     * Monotonic tokens guarding async updates against stale responses: when a
     * user leaves and re-enters a category/tab while a request is in flight,
     * the category alone is not enough to tell the old response apart.
     */
    private var globalToken = 0
    private var myListingsToken = 0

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

    /** Pull-to-refresh / retry: reload the first page of the active tab. */
    fun refresh() {
        if (!container.settingsRepository().hasKey) return
        if (_state.value.tab == AuctionsTab.MINE) {
            val mine = _myListings.value
            if (mine.isLoading || mine.isLoadingMore) return
            loadFirstMyListings()
        } else {
            if (_state.value.isLoading || _state.value.isLoadingMore) return
            loadFirstPage()
        }
    }

    /**
     * Switch the top-level tab. Ongoing/History reuse the global feed state
     * (loading the other side lazily); My listings fetches its first page the
     * first time it is opened.
     */
    fun selectTab(tab: AuctionsTab) {
        if (tab == _state.value.tab) return
        _state.update { it.copy(tab = tab) }
        when (tab) {
            AuctionsTab.ONGOING -> if (_state.value.category != AuctionCategory.ONGOING) {
                selectCategory(AuctionCategory.ONGOING)
            }

            AuctionsTab.HISTORY -> if (_state.value.category != AuctionCategory.COMPLETE) {
                selectCategory(AuctionCategory.COMPLETE)
            }

            AuctionsTab.MINE -> {
                val mine = _myListings.value
                if (!mine.hasLoaded && !mine.isLoading) loadFirstMyListings()
            }
        }
    }

    /** Switch the global feed between Ongoing and History; resets paging + filters. */
    fun selectCategory(category: AuctionCategory) {
        val tab = if (category == AuctionCategory.ONGOING) AuctionsTab.ONGOING else AuctionsTab.HISTORY
        if (category == _state.value.category && tab == _state.value.tab) return
        _state.update {
            it.copy(
                tab = tab,
                category = category,
                filters = AuctionFilterState(),
                sortMode = AuctionSortMode.END_TIME,
                listings = emptyList(),
                nextCursor = null,
                isLoadingMore = false,
                error = null,
                dataDelayedSeconds = null,
            )
        }
        loadFirstPage()
    }

    /** Append the next global-feed page when [AuctionsUiState.nextCursor] is set. */
    fun loadMore() {
        val current = _state.value
        val cursor = current.nextCursor ?: return
        val category = current.category
        val token = globalToken
        if (current.isLoading || current.isLoadingMore) return
        _state.update { it.copy(isLoadingMore = true, error = null) }
        viewModelScope.launch {
            try {
                val page = repo.getAuctionHouse(
                    cat = category,
                    limit = AuctionsRepository.PAGE_SIZE,
                    cursor = cursor,
                )
                _state.update { cur ->
                    if (token != globalToken || cur.category != category) {
                        cur
                    } else {
                        // De-duplicate by listing id: a refresh may have moved pages.
                        val seen = cur.listings.mapTo(mutableSetOf()) { it.id }
                        val appended = page.listings.filter { seen.add(it.id) }
                        cur.copy(
                            listings = cur.listings + appended,
                            nextCursor = page.nextCursor,
                            isLoadingMore = false,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { cur ->
                    if (token != globalToken || cur.category != category) cur
                    else cur.copy(isLoadingMore = false, error = describe(e))
                }
            }
        }
    }

    /** Switch the My listings status filter (ongoing / complete). */
    fun selectMyListings(category: AuctionCategory) {
        if (category == _myListings.value.category) return
        _myListings.value = MyListingsState(category = category)
        loadFirstMyListings()
    }

    /** Append the next My listings page when [MyListingsState.nextCursor] is set. */
    fun loadMoreMyListings() {
        val current = _myListings.value
        val cursor = current.nextCursor ?: return
        val category = current.category
        val token = myListingsToken
        if (current.isLoading || current.isLoadingMore || current.needsAccess) return
        _myListings.update { it.copy(isLoadingMore = true, error = null) }
        viewModelScope.launch {
            try {
                val page = repo.getMyAuctionHouse(
                    cat = category,
                    limit = AuctionsRepository.PAGE_SIZE,
                    cursor = cursor,
                )
                _myListings.update { cur ->
                    if (token != myListingsToken || cur.category != category) {
                        cur
                    } else {
                        val seen = cur.listings.mapTo(mutableSetOf()) { it.id }
                        val appended = page.listings.filter { seen.add(it.id) }
                        cur.copy(
                            listings = cur.listings + appended,
                            nextCursor = page.nextCursor,
                            isLoadingMore = false,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: AccessLevelException) {
                _myListings.update { cur ->
                    if (token != myListingsToken || cur.category != category) cur
                    else cur.copy(isLoadingMore = false, needsAccess = true)
                }
            } catch (e: Exception) {
                _myListings.update { cur ->
                    if (token != myListingsToken || cur.category != category) cur
                    else cur.copy(isLoadingMore = false, error = describe(e))
                }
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
        val bonuses = (item as? AuctionUniqueItem)?.bonuses.orEmpty()
        loadPriceHistory(item.id, item.name, item.type, bonuses)
    }

    /** Retry the price-history fetch after an error. */
    fun retryPriceHistory() {
        val current = _priceHistory.value ?: return
        loadPriceHistory(current.itemId, current.itemName, current.itemType, current.bonuses)
    }

    /** Quick filter: match all of the tapped listing's exact bonus rolls. */
    fun toggleSameBonuses() {
        _priceHistory.update { current ->
            if (current == null) return@update null
            val own = current.bonuses.associate { it.id to it.value }
            val alreadyMatching = current.bonusValueFilter == own
            current.copy(bonusValueFilter = if (alreadyMatching) emptyMap() else own)
        }
    }

    /**
     * Filter the sheet by one bonus roll (`value == null` clears that bonus'
     * filter; selecting the already-selected value toggles it off).
     */
    fun selectBonusValue(bonusId: Int, value: Int?) {
        _priceHistory.update { current ->
            if (current == null) return@update null
            val next = current.bonusValueFilter.toMutableMap()
            if (value == null || next[bonusId] == value) {
                next.remove(bonusId)
            } else {
                next[bonusId] = value
            }
            current.copy(bonusValueFilter = next)
        }
    }

    fun closePriceHistory() {
        historyJob?.cancel()
        historyJob = null
        _priceHistory.value = null
    }

    private fun loadPriceHistory(
        itemId: Long,
        itemName: String,
        itemType: AuctionItemType?,
        bonuses: List<AuctionItemBonus>,
    ) {
        historyJob?.cancel()
        _priceHistory.value = PriceHistoryState(
            itemId = itemId,
            itemName = itemName,
            itemType = itemType,
            bonuses = bonuses,
        )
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
                    bonuses = bonuses,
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
                    bonuses = bonuses,
                )
            }
        }
    }

    private fun loadFirstPage() {
        val category = _state.value.category
        val token = ++globalToken
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                val page = repo.getAuctionHouse(
                    cat = category,
                    limit = AuctionsRepository.PAGE_SIZE,
                )
                _state.update { cur ->
                    if (token != globalToken || cur.category != category) {
                        cur
                    } else {
                        cur.copy(
                            listings = page.listings,
                            nextCursor = page.nextCursor,
                            isLoading = false,
                            dataDelayedSeconds = page.delaySeconds,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { cur ->
                    if (token != globalToken || cur.category != category) cur
                    else cur.copy(isLoading = false, error = describe(e))
                }
            }
        }
    }

    private fun loadFirstMyListings() {
        val category = _myListings.value.category
        val token = ++myListingsToken
        _myListings.update { it.copy(isLoading = true, error = null, needsAccess = false) }
        viewModelScope.launch {
            try {
                val page = repo.getMyAuctionHouse(
                    cat = category,
                    limit = AuctionsRepository.PAGE_SIZE,
                )
                _myListings.update { cur ->
                    if (token != myListingsToken || cur.category != category) {
                        cur
                    } else {
                        cur.copy(
                            listings = page.listings,
                            nextCursor = page.nextCursor,
                            isLoading = false,
                            isLoadingMore = false,
                            hasLoaded = true,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: AccessLevelException) {
                _myListings.update { cur ->
                    if (token != myListingsToken || cur.category != category) {
                        cur
                    } else {
                        cur.copy(
                            listings = emptyList(),
                            nextCursor = null,
                            isLoading = false,
                            isLoadingMore = false,
                            error = null,
                            needsAccess = true,
                            hasLoaded = true,
                        )
                    }
                }
            } catch (e: Exception) {
                _myListings.update { cur ->
                    if (token != myListingsToken || cur.category != category) cur
                    else cur.copy(isLoading = false, isLoadingMore = false, error = describe(e))
                }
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