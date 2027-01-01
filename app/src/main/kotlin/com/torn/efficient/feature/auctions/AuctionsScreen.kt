package com.torn.efficient.feature.auctions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.AuctionCategory
import com.torn.efficient.feature.auctions.components.AuctionCard
import com.torn.efficient.feature.auctions.components.FilterBar
import com.torn.efficient.feature.auctions.components.PriceHistorySheet
import com.torn.efficient.ui.AuctionsIcon
import com.torn.efficient.ui.Formatting
import com.torn.efficient.ui.browser.GameTarget
import com.torn.efficient.ui.browser.LocalGameLinks
import com.torn.efficient.ui.components.EmptyState
import com.torn.efficient.ui.rememberClock

/**
 * Auction House browser tab (plan §9): read-only listing of the global
 * auction house — ongoing and completed (sales history) — plus your own
 * listings (requires a Limited/Full/Custom key with sensitive data), with
 * client-side filters, cursor paging and pull-to-refresh.
 *
 * No bidding, no listing actions: this feature is deliberately read-only.
 */
@Composable
fun AuctionsScreen(
    container: ServiceContainer,
    modifier: Modifier = Modifier,
) {
    val vm: AuctionsViewModel = viewModel { AuctionsViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val myListings by vm.myListings.collectAsStateWithLifecycle()
    val priceHistory by vm.priceHistory.collectAsStateWithLifecycle()

    // Load on entry (first page only once a key exists; late sign-in is
    // picked up because the effect re-runs when the tab re-enters composition).
    LaunchedEffect(Unit) { vm.onScreenOpened() }

    // Countdown clock ticks only while there is something to count down to.
    val hasLiveRows =
        (state.tab == AuctionsTab.ONGOING && state.listings.isNotEmpty()) ||
            (state.tab == AuctionsTab.MINE &&
                myListings.category == AuctionCategory.ONGOING &&
                myListings.listings.isNotEmpty())
    val nowMs = rememberClock(active = hasLiveRows)

    when {
        !container.settingsRepository().hasKey -> Centered {
            EmptyState(
                icon = AuctionsIcon,
                title = "Not signed in",
                text = "Sign in with your Torn API key to browse the auction house.",
            )
        }

        else -> PullToRefreshBox(
            isRefreshing = if (state.tab == AuctionsTab.MINE) myListings.isLoading else state.isLoading,
            onRefresh = { vm.refresh() },
            modifier = modifier.fillMaxSize(),
        ) {
            AuctionsBody(state = state, myListings = myListings, nowMs = nowMs, vm = vm)
        }
    }

    // Price-history sheet: opened by tapping a listing card (Phase 2).
    val history = priceHistory
    if (history != null) {
        PriceHistorySheet(
            state = history,
            onDismiss = vm::closePriceHistory,
            onRetry = vm::retryPriceHistory,
            onToggleSameBonuses = vm::toggleSameBonuses,
            onSelectBonusValue = vm::selectBonusValue,
        )
    }
}

@Composable
private fun AuctionsBody(
    state: AuctionsUiState,
    myListings: MyListingsState,
    nowMs: Long,
    vm: AuctionsViewModel,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = state.tab.ordinal,
            modifier = Modifier.fillMaxWidth(),
        ) {
            AuctionsTab.entries.forEach { tab ->
                Tab(
                    selected = state.tab == tab,
                    onClick = { vm.selectTab(tab) },
                    text = { Text(tab.label) },
                )
            }
        }

        // Open Torn's Auction House page in the in-app browser (for bidding or
        // listing — this feature itself stays read-only).
        val links = LocalGameLinks.current
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { links.open(GameTarget.AuctionHouse) }) {
                Text("Open auction house")
            }
        }

        when (state.tab) {
            AuctionsTab.MINE -> MyListingsBody(mine = myListings, nowMs = nowMs, vm = vm)
            AuctionsTab.ONGOING, AuctionsTab.HISTORY ->
                GlobalFeedBody(state = state, nowMs = nowMs, vm = vm)
        }
    }
}

@Composable
private fun ColumnScope.GlobalFeedBody(
    state: AuctionsUiState,
    nowMs: Long,
    vm: AuctionsViewModel,
) {
    var showFilters by rememberSaveable { mutableStateOf(false) }

    // Filter + sort run client-side over the loaded pages (pure functions).
    val visible = remember(state.listings, state.filters, state.sortMode, state.category, nowMs) {
        sortAuctions(
            applyAuctionFilters(state.listings, state.filters, state.category, nowMs / 1000L),
            state.sortMode,
            state.category,
        )
    }

    // Auto-load the next page when scrolling near the end of the list.
    // Keyed remember: derivedStateOf must see the current cursor/size, not
    // the first-composition state it would otherwise capture.
    val listState = rememberLazyListState()
    val nearEnd by remember(state.category, state.nextCursor, state.listings.size) {
        derivedStateOf {
            state.nextCursor != null &&
                listState.firstVisibleItemIndex >= (state.listings.size - 5).coerceAtLeast(0)
        }
    }
    LaunchedEffect(nearEnd, visible.size, state.category) {
        if (nearEnd) vm.loadMore()
    }

    // Staleness banner: ongoing listings are globally cached by Torn
    // (~15 min), so a pull-to-refresh may still return the same set.
    val delay = state.dataDelayedSeconds
    if (state.category == AuctionCategory.ONGOING && delay != null && delay > 0) {
        Text(
            text = "Ongoing listings are globally cached by Torn for about ${Formatting.duration(delay.toLong())} — a refresh may show the same set.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
    }

    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        TextButton(onClick = { showFilters = !showFilters }) {
            val count = state.filters.activeCount
            Text(if (count == 0) "Filters" else "Filters ($count)")
        }
    }

    if (showFilters) {
        val bonusOptions = remember(state.listings) { availableBonuses(state.listings) }
        val statBounds = remember(state.listings) { statSliderBounds(state.listings) }
        FilterBar(
            filters = state.filters,
            sortMode = state.sortMode,
            availableBonuses = bonusOptions,
            statBounds = statBounds,
            onFilters = { next -> vm.setFilters { next } },
            onSortMode = vm::setSortMode,
            onClear = vm::clearFilters,
        )
    }

    when {
        state.error != null && visible.isEmpty() -> Centered {
            EmptyState(
                icon = AuctionsIcon,
                title = "Couldn't load listings",
                text = state.error ?: "Unknown error",
                action = { Button(onClick = { vm.refresh() }) { Text("Retry") } },
            )
        }

        visible.isEmpty() && !state.isLoading -> Centered {
            EmptyState(
                icon = AuctionsIcon,
                title = if (state.filters.isEmpty) "No listings" else "No matches",
                text = if (state.filters.isEmpty) {
                    "Nothing on this side of the market right now."
                } else {
                    "No loaded listing matches the current filters."
                },
            )
        }

        else -> LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(visible, key = { it.id }) { listing ->
                AuctionCard(
                    listing = listing,
                    category = state.category,
                    nowMs = nowMs,
                    onClick = if (listing.item != null) {
                        { vm.openPriceHistory(listing) }
                    } else {
                        null
                    },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            item {
                LoadMoreFooter(
                    hasMore = state.nextCursor != null,
                    isLoadingMore = state.isLoadingMore,
                    onLoadMore = vm::loadMore,
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.MyListingsBody(
    mine: MyListingsState,
    nowMs: Long,
    vm: AuctionsViewModel,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AuctionCategory.entries.forEach { category ->
            FilterChip(
                selected = mine.category == category,
                onClick = { vm.selectMyListings(category) },
                label = { Text(category.label) },
            )
        }
    }

    when {
        mine.needsAccess -> Centered {
            EmptyState(
                icon = AuctionsIcon,
                title = "Needs a Limited key",
                text = "Seeing your own listings needs a Limited, Full or Custom API key with sensitive data enabled. Update it in the Account tab.",
            )
        }

        mine.error != null && mine.listings.isEmpty() -> Centered {
            EmptyState(
                icon = AuctionsIcon,
                title = "Couldn't load your listings",
                text = mine.error ?: "Unknown error",
                action = { Button(onClick = { vm.refresh() }) { Text("Retry") } },
            )
        }

        mine.listings.isEmpty() && !mine.isLoading -> Centered {
            EmptyState(
                icon = AuctionsIcon,
                title = "No listings",
                text = if (mine.category == AuctionCategory.ONGOING) {
                    "You have no ongoing auctions right now."
                } else {
                    "You have no completed auctions yet."
                },
            )
        }

        else -> {
            val listState = rememberLazyListState()
            val nearEnd by remember(mine.category, mine.nextCursor, mine.listings.size) {
                derivedStateOf {
                    mine.nextCursor != null &&
                        listState.firstVisibleItemIndex >= (mine.listings.size - 5).coerceAtLeast(0)
                }
            }
            LaunchedEffect(nearEnd, mine.listings.size, mine.category) {
                if (nearEnd) vm.loadMoreMyListings()
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(mine.listings, key = { it.id }) { listing ->
                    AuctionCard(
                        listing = listing,
                        category = mine.category,
                        nowMs = nowMs,
                        onClick = if (listing.item != null) {
                            { vm.openPriceHistory(listing) }
                        } else {
                            null
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                item {
                    LoadMoreFooter(
                        hasMore = mine.nextCursor != null,
                        isLoadingMore = mine.isLoadingMore,
                        onLoadMore = vm::loadMoreMyListings,
                    )
                }
            }
        }
    }
}

/** "Load more" / "Loading…" footer shared by the global and own-listings lists. */
@Composable
private fun LoadMoreFooter(
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
) {
    if (!hasMore) return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoadingMore) {
            Text(
                "Loading…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            TextButton(onClick = onLoadMore) { Text("Load more") }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
