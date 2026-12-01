package com.torn.efficient.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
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

@Composable
fun AppRoot(
    modifier: Modifier = Modifier,
    container: ServiceContainer,
) {
    val tabs = Tab.values()
    var selected by rememberSaveable { mutableIntStateOf(0) }

    NavigationBar {
        tabs.forEachIndexed { index, tab ->
            NavigationBarItem(
                selected = selected == index,
                onClick = { selected = index },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label) },
            )
        }
    }

    val contentModifier = modifier
        .padding(bottom = 80.dp)
    when (tabs[selected]) {
        Tab.STATUS -> StatusScreen(
            container = container,
            modifier = contentModifier,
            onGoToAccount = { selected = Tab.ACCOUNT.ordinal },
        )
        Tab.EVENTS -> EventsScreen(container = container, modifier = contentModifier)
        Tab.CHAIN -> ChainScreen(container = container, modifier = contentModifier)
        Tab.ACCOUNT -> SessionScreen(container = container, modifier = contentModifier)
    }
}