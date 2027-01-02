package com.torn.efficient.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.feature.auctions.AuctionsScreen
import com.torn.efficient.feature.chaining.ChainScreen
import com.torn.efficient.feature.events.EventsScreen
import com.torn.efficient.feature.events.EventsViewModel
import com.torn.efficient.feature.market.MarketScreen
import com.torn.efficient.feature.session.SessionScreen
import com.torn.efficient.feature.status.StatusScreen
import com.torn.efficient.core.data.RefreshScope
import com.torn.efficient.ui.browser.BrowserHost
import com.torn.efficient.ui.browser.GameBrowserScreen
import com.torn.efficient.ui.browser.GameLinkHandler
import com.torn.efficient.ui.browser.LocalGameLinks

private enum class Tab(val label: String, val icon: ImageVector) {
    STATUS("Status", Icons.Filled.Home),
    SOCIAL("Social", SocialIcon),
    AUCTIONS("Auctions", AuctionsIcon),
    CHAIN("Chain", Icons.Filled.Build),
    MARKET("Market", MarketIcon),
    ACCOUNT("Account", Icons.Filled.AccountCircle),
}

/**
 * Chat-bubble icon for the Social tab. It is not part of the small default
 * set shipped with material-icons-core, so it is defined inline rather than
 * pulling in material-icons-extended (the app stays dependency-light).
 */
private val SocialIcon = ImageVector.Builder(
    name = "SocialIcon",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    addPath(
        pathData = PathBuilder().apply {
            // Material "chat" bubble outline (24dp grid).
            moveTo(20f, 2f)
            lineTo(4f, 2f)
            curveTo(2.9f, 2f, 2f, 2.9f, 2f, 4f)
            lineTo(2f, 22f)
            lineTo(6f, 18f)
            lineTo(20f, 18f)
            curveTo(21.1f, 18f, 22f, 17.1f, 22f, 16f)
            lineTo(22f, 4f)
            curveTo(22f, 2.9f, 21.1f, 2f, 20f, 2f)
            close()
        }.nodes,
        // Solid black, like the generated Material icons: the Icon composable
        // recolors it with the tab tint.
        fill = SolidColor(Color.Black),
    )
}.build()

/** Rising line-chart icon for the Market tab (inline, no extended icons). */
private val MarketIcon = ImageVector.Builder(
    name = "MarketIcon",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    addPath(
        pathData = PathBuilder().apply {
            // Material "show_chart" (24dp grid): rising market line.
            moveTo(3.5f, 18.49f)
            lineTo(9.5f, 12.48f)
            lineTo(13.5f, 16.46f)
            lineTo(21.99f, 6.92f)
            lineTo(20.58f, 5.51f)
            lineTo(13.49f, 13.48f)
            lineTo(9.49f, 9.5f)
            lineTo(2.09f, 17.08f)
            close()
        }.nodes,
        fill = SolidColor(Color.Black),
    )
}.build()

/**
 * Price-tag icon for the Auctions tab ("local offer" Material glyph). Like
 * [SocialIcon], it is hand-built because material-icons-extended is not a
 * dependency; the Icon composable recolors it with the tab tint.
 */
internal val AuctionsIcon = ImageVector.Builder(
    name = "AuctionsIcon",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    addPath(
        pathData = PathBuilder().apply {
            // Material "local_offer" (price tag) outline (24dp grid).
            moveTo(21.41f, 11.58f)
            lineTo(12.41f, 2.58f)
            curveTo(12.04f, 2.21f, 11.55f, 2f, 11.03f, 2f)
            lineTo(4f, 2f)
            curveTo(2.9f, 2f, 2f, 2.9f, 2f, 4f)
            lineTo(2f, 11.03f)
            curveTo(2f, 11.55f, 2.21f, 12.04f, 2.59f, 12.41f)
            lineTo(11.58f, 21.41f)
            curveTo(12.36f, 22.19f, 13.63f, 22.19f, 14.41f, 21.41f)
            lineTo(21.41f, 14.41f)
            curveTo(22.19f, 13.63f, 22.19f, 12.36f, 21.41f, 11.58f)
            close()
            // Tag hole.
            moveTo(6.5f, 8f)
            curveTo(5.67f, 8f, 5f, 7.33f, 5f, 6.5f)
            curveTo(5f, 5.67f, 5.67f, 5f, 6.5f, 5f)
            curveTo(7.33f, 5f, 8f, 5.67f, 8f, 6.5f)
            curveTo(8f, 7.33f, 7.33f, 8f, 6.5f, 8f)
            close()
        }.nodes,
        fill = SolidColor(Color.Black),
    )
}.build()

/**
 * App shell plus the single in-app browser overlay.
 *
 * [MainShell] stays composed while the browser is open, so every tab keeps its
 * scroll position, deck index and expanded cards across the round trip; only
 * the browser destination enters and leaves composition (plan §7.1).
 */
@Composable
fun AppRoot(
    container: ServiceContainer,
    host: BrowserHost,
    modifier: Modifier = Modifier,
    pendingAppTarget: AppTarget? = null,
    onAppTargetConsumed: () -> Unit = {},
) {
    val links = remember(host) { GameLinkHandler { host.open(it) } }
    CompositionLocalProvider(LocalGameLinks provides links) {
        Box(modifier.fillMaxSize()) {
            MainShell(
                container = container,
                links = links,
                pendingAppTarget = pendingAppTarget,
                onAppTargetConsumed = onAppTargetConsumed,
            )
            AnimatedVisibility(visible = host.isOpen, enter = fadeIn(), exit = fadeOut()) {
                GameBrowserScreen(
                    host = host,
                    onClose = { scopes: Set<RefreshScope> ->
                        // Return-refresh (plan §10): debounced at the source (1.5 s guard in BrowserHost).
                        if (scopes.isNotEmpty()) container.refreshBus.requestAll(scopes)
                    },
                )
            }
        }
    }
}

/** Accessibility label for the Social tab icon, including the unread dot. */
internal fun socialTabContentDescription(unseenEvents: Int): String =
    if (unseenEvents > 0) {
        "Social, $unseenEvents unseen ${if (unseenEvents == 1) "event" else "events"}"
    } else {
        "Social"
    }

/**
 * The 5-tab shell: a Scaffold with a centered top bar (current tab name) and
 * the bottom-aligned [NavigationBar]. Content fills the remaining space.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainShell(
    container: ServiceContainer,
    links: GameLinkHandler,
    pendingAppTarget: AppTarget? = null,
    onAppTargetConsumed: () -> Unit = {},
) {
    val tabs = Tab.values()
    var index by rememberSaveable { mutableIntStateOf(0) }
    val selectedTab = tabs[index.coerceIn(0, tabs.size - 1)]
    val pendingStockId = (pendingAppTarget as? AppTarget.StockDetail)?.stockId
    LaunchedEffect(pendingStockId) {
        if (pendingStockId != null) index = tabs.indexOf(Tab.MARKET)
    }

    // Created here (not only inside EventsScreen) so the unseen-event count is
    // fetched at shell start and shared with the Social tab badge.
    val eventsVm: EventsViewModel = viewModel { EventsViewModel(container) }
    val unseenEvents by container.eventsRepository().unseenEventCount
        .collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = { CenterAlignedTopAppBar(title = { Text(selectedTab.label) }) },
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    val showBadge = tab == Tab.SOCIAL && unseenEvents > 0
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { index = tabs.indexOf(tab) },
                        icon = {
                            if (showBadge) {
                                BadgedBox(
                                    badge = {
                                        // Larger unread dot with a thick white ring so it
                                        // stands out against the navigation bar in any theme.
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .background(
                                                    color = MaterialTheme.colorScheme.error,
                                                    shape = CircleShape,
                                                )
                                                .border(
                                                    width = 2.5.dp,
                                                    color = Color.White,
                                                    shape = CircleShape,
                                                ),
                                        )
                                    },
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = socialTabContentDescription(unseenEvents),
                                    )
                                }
                            } else {
                                Icon(tab.icon, contentDescription = tab.label)
                            }
                        },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            when (selectedTab) {
                Tab.STATUS -> StatusScreen(
                    container = container,
                    modifier = Modifier.fillMaxSize(),
                    onGoToAccount = { index = tabs.indexOf(Tab.ACCOUNT) },
                )
                Tab.SOCIAL -> EventsScreen(
                    container = container,
                    modifier = Modifier.fillMaxSize(),
                    vm = eventsVm,
                )
                Tab.AUCTIONS -> AuctionsScreen(
                    container = container,
                    modifier = Modifier.fillMaxSize(),
                )
                Tab.CHAIN -> ChainScreen(container = container, modifier = Modifier.fillMaxSize(), links = links)
                Tab.MARKET -> MarketScreen(
                    container = container,
                    modifier = Modifier.fillMaxSize(),
                    onGoToAccount = { index = tabs.indexOf(Tab.ACCOUNT) },
                    pendingStockId = pendingStockId,
                    onPendingStockConsumed = onAppTargetConsumed,
                )
                Tab.ACCOUNT -> SessionScreen(container = container, modifier = Modifier.fillMaxSize())
            }
        }
    }
}
