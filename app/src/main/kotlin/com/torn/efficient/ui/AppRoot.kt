package com.torn.efficient.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.feature.chaining.ChainScreen
import com.torn.efficient.feature.events.EventsScreen
import com.torn.efficient.feature.session.SessionScreen
import com.torn.efficient.feature.status.StatusScreen

private enum class Tab(val label: String, val icon: ImageVector) {
    STATUS("Status", Icons.Filled.Home),
    EVENTS("Events", Icons.Filled.Notifications),
    CHAIN("Chain", Icons.Filled.Build),
    ACCOUNT("Account", Icons.Filled.AccountCircle),
}

/**
 * App shell: a Scaffold with a centered top bar (current tab name) and the
 * bottom-aligned [NavigationBar]. Content fills the remaining space.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(
    modifier: Modifier = Modifier,
    container: ServiceContainer,
) {
    val tabs = Tab.values()
    var index by rememberSaveable { mutableIntStateOf(0) }
    val selectedTab = tabs[index.coerceIn(0, tabs.size - 1)]

    Scaffold(
        modifier = modifier,
        topBar = { CenterAlignedTopAppBar(title = { Text(selectedTab.label) }) },
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { index = tabs.indexOf(tab) },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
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
                Tab.EVENTS -> EventsScreen(container = container, modifier = Modifier.fillMaxSize())
                Tab.CHAIN -> ChainScreen(container = container, modifier = Modifier.fillMaxSize())
                Tab.ACCOUNT -> SessionScreen(container = container, modifier = Modifier.fillMaxSize())
            }
        }
    }
}
