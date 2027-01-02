package com.torn.efficient.feature.market

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.AlertDirection
import com.torn.efficient.core.model.PortfolioPosition
import com.torn.efficient.core.model.PortfolioSummary
import com.torn.efficient.core.model.PriceAlert
import com.torn.efficient.core.model.Stock
import com.torn.efficient.core.model.StockRange
import com.torn.efficient.core.notif.Notifier
import com.torn.efficient.ui.browser.GameTarget
import com.torn.efficient.ui.browser.LocalGameLinks
import com.torn.efficient.ui.components.EmptyState
import com.torn.efficient.ui.components.SectionCard
import com.torn.efficient.ui.components.SectionHeader
import com.torn.efficient.ui.rememberMinuteClock
import com.torn.efficient.ui.theme.gainColor

/**
 * The fifth bottom tab: read-only Torn stock market.
 *
 * Market and Portfolio sub-tabs are cache-first (Room), refreshed on tab
 * entry, pull-to-refresh and return from the Torn browser. There is no timer
 * or foreground polling; local price alerts are evaluated on those refreshes
 * and by the existing 15-minute background worker.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketScreen(
    container: ServiceContainer,
    modifier: Modifier = Modifier,
    onGoToAccount: () -> Unit = {},
    pendingStockId: Int? = null,
    onPendingStockConsumed: () -> Unit = {},
) {
    val vm: MarketViewModel = viewModel { MarketViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val settings = remember(container) { container.settingsRepository() }
    val links = LocalGameLinks.current

    var editor by remember { mutableStateOf<AlertEditor?>(null) }
    var notificationsEnabled by remember { mutableStateOf(Notifier.hasPermission(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> notificationsEnabled = granted }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsEnabled = Notifier.hasPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val launchNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !Notifier.hasPermission(context)
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val requestPermissionOnFirstAlert: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !Notifier.hasPermission(context) &&
            !settings.stockAlertPermissionAsked
        ) {
            settings.stockAlertPermissionAsked = true
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Recreated on every tab entry (composable leaves composition), so this is
    // an explicit screen-open refresh — not a timer.
    LaunchedEffect(Unit) { vm.onScreenOpened() }

    // Detail route saved across process recreation; BackHandler lives in detail.
    var routeStockId by rememberSaveable { mutableStateOf<Int?>(null) }
    var routeRange by rememberSaveable { mutableStateOf(StockRange.DEFAULT.apiValue) }

    // Notification deep link -> Market detail; stale/unknown ids are ignored.
    LaunchedEffect(pendingStockId, state.stocks, state.cachedDetails, state.loading) {
        val id = pendingStockId ?: return@LaunchedEffect
        if (id <= 0) {
            onPendingStockConsumed()
            return@LaunchedEffect
        }
        val exists = state.stocks.any { it.id == id } ||
            state.cachedDetails.containsKey(id) ||
            state.charts.keys.any { it.first == id }
        if (exists) {
            routeStockId = id
            routeRange = StockRange.DEFAULT.apiValue
            vm.openStock(id, StockRange.DEFAULT)
            onPendingStockConsumed()
        } else if (!state.loading) {
            onPendingStockConsumed()
        }
    }

    // Keeps the ViewModel detail in sync with the saved route (process restore
    // or a newly refreshed stock list) without double-opening on clicks.
    LaunchedEffect(
        routeStockId,
        routeRange,
        state.detailStockId,
        state.detailRange,
        state.stocks,
        state.loading,
    ) {
        val id = routeStockId ?: return@LaunchedEffect
        val range = StockRange.fromApiValue(routeRange) ?: StockRange.DEFAULT
        if (state.detailStockId != id) {
            val exists = state.stocks.any { it.id == id } ||
                state.cachedDetails.containsKey(id) ||
                state.charts.keys.any { it.first == id }
            if (exists) {
                vm.openStock(id, range)
            } else if (!state.loading) {
                routeStockId = null
                vm.closeStock()
            }
        } else if (state.detailRange != range) {
            vm.selectRange(range)
        }
    }

    val openStock: (Int) -> Unit = { id ->
        routeStockId = id
        routeRange = StockRange.DEFAULT.apiValue
        vm.openStock(id, StockRange.DEFAULT)
    }
    val closeStock: () -> Unit = {
        routeStockId = null
        vm.closeStock()
    }
    val selectRange: (StockRange) -> Unit = { range ->
        routeRange = range.apiValue
        vm.selectRange(range)
    }
    val editAlert: (Stock, PriceAlert) -> Unit = { stock, alert ->
        editor = AlertEditor(stock = stock, alert = alert)
    }
    val addAlert: (Stock) -> Unit = { stock ->
        editor = AlertEditor(stock = stock, alert = null)
    }
    val saveAlert: (AlertEditor, AlertDirection, Double) -> Unit = { target, direction, threshold ->
        val existing = target.alert
        if (existing == null) {
            vm.createAlert(target.stock.id, direction, threshold)
        } else {
            vm.updateAlert(existing, direction, threshold)
        }
        requestPermissionOnFirstAlert()
        editor = null
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (routeStockId != null) {
            StockDetailScreen(
                stockId = routeStockId!!,
                state = state,
                onBack = closeStock,
                onToggleWatchlist = { vm.toggleWatchlist(routeStockId!!) },
                onSelectRange = selectRange,
                onRetry = { vm.refreshDetail() },
                onAddAlert = addAlert,
                onEditAlert = editAlert,
                onToggleAlert = { id, enabled -> vm.setAlertEnabled(id, enabled) },
                onDeleteAlert = { id -> vm.deleteAlert(id) },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            MarketHome(
                state = state,
                vm = vm,
                onGoToAccount = onGoToAccount,
                onOpenApiKey = { links.open(GameTarget.ApiKeyPage) },
                onOpenStock = openStock,
                onEditAlert = editAlert,
            )
        }
    }

    editor?.let { target ->
        AlertEditorSheet(
            editor = target,
            notificationsEnabled = notificationsEnabled || Notifier.hasPermission(context),
            onRequestPermission = launchNotificationPermission,
            onOpenSettings = { openNotificationSettings(context) },
            onDismiss = { editor = null },
            onSave = { direction, threshold -> saveAlert(target, direction, threshold) },
            onDelete = target.alert?.let { alert ->
                {
                    vm.deleteAlert(alert.id)
                    editor = null
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MarketHome(
    state: MarketUiState,
    vm: MarketViewModel,
    onGoToAccount: () -> Unit,
    onOpenApiKey: () -> Unit,
    onOpenStock: (Int) -> Unit,
    onEditAlert: (Stock, PriceAlert) -> Unit,
) {
    when {
        !state.hasKey -> Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            EmptyState(
                icon = Icons.Filled.AccountCircle,
                title = "Not signed in",
                text = "Sign in with your Torn API key to browse the stock market.",
                action = { Button(onClick = onGoToAccount) { Text("Open Account") } },
            )
        }

        state.loading && state.stocks.isEmpty() -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }

        state.stocks.isEmpty() -> Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            EmptyState(
                icon = Icons.Filled.Warning,
                title = if (state.marketError != null) "Sync failed" else "No stocks",
                text = state.marketError ?: "Torn returned no stock market data.",
                action = { Button(onClick = { vm.refresh(force = true) }) { Text("Refresh") } },
            )
        }

        else -> {
            val now = rememberMinuteClock(active = true)
            Column(modifier = Modifier.fillMaxSize()) {
                MarketSectionControl(
                    selected = state.section,
                    onSelect = vm::selectSection,
                )
                PullToRefreshBox(
                    isRefreshing = state.refreshing,
                    onRefresh = { vm.refresh(force = true) },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when (state.section) {
                        MarketSection.MARKET -> MarketList(
                            state = state,
                            now = now,
                            vm = vm,
                            onOpenStock = onOpenStock,
                        )
                        MarketSection.PORTFOLIO -> PortfolioList(
                            state = state,
                            now = now,
                            vm = vm,
                            onGoToAccount = onGoToAccount,
                            onOpenApiKey = onOpenApiKey,
                            onOpenStock = onOpenStock,
                            onEditAlert = onEditAlert,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MarketSectionControl(
    selected: MarketSection,
    onSelect: (MarketSection) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
    ) {
        MarketSection.entries.forEach { section ->
            val active = section == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { onSelect(section) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = section.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (active) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun MarketList(
    state: MarketUiState,
    now: Long,
    vm: MarketViewModel,
    onOpenStock: (Int) -> Unit,
) {
    val filtered = remember(state.stocks, state.watchlist, state.query, state.filter, state.sort) {
        MarketFilters.apply(
            stocks = state.stocks,
            watchlist = state.watchlist,
            query = state.query,
            filter = state.filter,
            sort = state.sort,
        )
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        if (state.marketError != null) {
            item(key = "error") {
                ErrorBanner(
                    message = state.marketError,
                    onRetry = { vm.refresh(force = true) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        item(key = "search") {
            OutlinedTextField(
                value = state.query,
                onValueChange = vm::setQuery,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text("Search stocks") },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        item(key = "filters") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MarketFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = state.filter == filter,
                        onClick = { vm.setFilter(filter) },
                        label = { Text(filter.label) },
                    )
                }
            }
        }
        item(key = "sort") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Sort",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MarketSort.entries.forEach { sort ->
                    FilterChip(
                        selected = state.sort == sort,
                        onClick = { vm.setSort(sort) },
                        label = { Text(sort.label) },
                    )
                }
            }
        }
        item(key = "meta") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = MarketFormatting.updatedAgo(state.lastUpdatedAt ?: 0L, now),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${filtered.size} stocks",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (filtered.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = if (state.filter == MarketFilter.WATCHLIST) {
                        Icons.Filled.Star
                    } else {
                        Icons.Filled.Search
                    },
                    title = if (state.filter == MarketFilter.WATCHLIST) "Watchlist is empty" else "No matches",
                    text = if (state.filter == MarketFilter.WATCHLIST) {
                        "Tap the star on any stock to add it here."
                    } else {
                        "Try a different name or ticker."
                    },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        } else {
            items(filtered, key = { it.id }) { stock ->
                Column {
                    StockRow(
                        stock = stock,
                        watched = stock.id in state.watchlist,
                        cachedDetail = state.cachedDetails[stock.id],
                        hasAlert = state.alerts.any { it.stockId == stock.id },
                        onOpen = { onOpenStock(stock.id) },
                        onToggleWatchlist = { vm.toggleWatchlist(stock.id) },
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    )
                }
            }
        }
    }
}

@Composable
private fun PortfolioList(
    state: MarketUiState,
    now: Long,
    vm: MarketViewModel,
    onGoToAccount: () -> Unit,
    onOpenApiKey: () -> Unit,
    onOpenStock: (Int) -> Unit,
    onEditAlert: (Stock, PriceAlert) -> Unit,
) {
    val summary = state.portfolio
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        if (state.portfolioError != null) {
            item(key = "portfolio_error") {
                ErrorBanner(
                    message = state.portfolioError,
                    onRetry = { vm.refresh(force = true) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        if (state.portfolioLimited) {
            item(key = "limited") {
                LimitedKeyCard(
                    onGoToAccount = onGoToAccount,
                    onOpenApiKey = onOpenApiKey,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        } else {
            item(key = "summary") {
                PortfolioSummaryCard(
                    summary = summary,
                    now = now,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            if (summary.positions.isEmpty()) {
                item(key = "no_holdings") {
                    EmptyState(
                        icon = Icons.Filled.Star,
                        title = "No holdings yet",
                        text = "Browse the market to see all Torn stocks.",
                        action = {
                            Button(onClick = { vm.selectSection(MarketSection.MARKET) }) {
                                Text("Browse Market")
                            }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            } else {
                item(key = "holdings_header") {
                    SectionHeader(
                        title = "Holdings",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                items(summary.positions, key = { it.stockId }) { position ->
                    HoldingRow(
                        position = position,
                        onOpen = position.stock?.let { stock -> { onOpenStock(stock.id) } },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
            }
        }
        item(key = "alerts_card") {
            AlertsCard(
                state = state,
                onToggleAlert = { id, enabled -> vm.setAlertEnabled(id, enabled) },
                onEditAlert = onEditAlert,
                onDeleteAlert = { id -> vm.deleteAlert(id) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun PortfolioSummaryCard(
    summary: PortfolioSummary,
    now: Long,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Portfolio value",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = MarketFormatting.price(summary.totalValue),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            val cost = summary.estimatedCostBasis
            if (cost != null) {
                Text(
                    text = "Est. cost basis ${MarketFormatting.price(cost)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val ret = summary.estimatedReturn
            val retPercent = summary.estimatedReturnPercent
            if (ret != null) {
                ReturnText(amount = ret, percent = retPercent)
                Text(
                    text = "Estimated total return from purchase transactions.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (summary.positions.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                AllocationBar(positions = summary.positions)
            }
            Text(
                text = MarketFormatting.updatedAgo(
                    summary.positions.maxOfOrNull { it.stock?.updatedAt ?: 0L } ?: 0L,
                    now,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HoldingRow(
    position: PortfolioPosition,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val fallback = Stock(
        id = position.stockId,
        name = "Stock #${position.stockId}",
        acronym = "#${position.stockId}",
        price = if (position.shares > 0L) position.marketValue / position.shares else 0.0,
    )
    val stock = position.stock ?: fallback
    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StockLogo(stock = stock, size = 40.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stock.acronym,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stock.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${MarketFormatting.shares(position.shares)} shares",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val bonus = position.bonus
                if (bonus != null) {
                    BonusProgressText(
                        available = bonus.available,
                        progress = bonus.progress,
                        frequency = bonus.frequency,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = MarketFormatting.price(position.marketValue),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                val ret = position.estimatedReturn
                val retPercent = position.estimatedReturnPercent
                if (ret != null) {
                    ReturnText(amount = ret, percent = retPercent)
                }
                Text(
                    text = String.format(java.util.Locale.US, "%.1f%% of portfolio", position.allocationPercent),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LimitedKeyCard(
    onGoToAccount: () -> Unit,
    onOpenApiKey: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Limited Access key required",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Viewing your stock portfolio needs a Torn API key with Limited access. " +
                    "Market browsing and price alerts still work with your current key.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(onClick = onGoToAccount) { Text("Open Account") }
                OutlinedButton(onClick = onOpenApiKey) { Text("Torn API settings") }
            }
        }
    }
}

@Composable
private fun AlertsCard(
    state: MarketUiState,
    onToggleAlert: (Long, Boolean) -> Unit,
    onEditAlert: (Stock, PriceAlert) -> Unit,
    onDeleteAlert: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionCard(
        title = "Price alerts",
        modifier = modifier,
    ) {
        if (state.alerts.isEmpty()) {
            Text(
                text = "No price alerts yet. Open a stock to add one; alerts are checked on " +
                    "refresh and every 15 minutes in the background.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            state.alerts.forEach { alert ->
                val stock = state.stockById(alert.stockId) ?: Stock(
                    id = alert.stockId,
                    name = "Stock #${alert.stockId}",
                    acronym = "#${alert.stockId}",
                    price = alert.threshold,
                )
                AlertRow(
                    alert = alert,
                    stock = stock,
                    onToggle = { enabled -> onToggleAlert(alert.id, enabled) },
                    onEdit = { onEditAlert(stock, alert) },
                    onDelete = { onDeleteAlert(alert.id) },
                )
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            )
            Text(
                text = "Local alerts check on refresh and every 15 minutes while the app syncs in " +
                    "the background — not real-time.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
