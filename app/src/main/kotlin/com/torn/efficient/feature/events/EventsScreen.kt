package com.torn.efficient.feature.events

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.TornEvent
import com.torn.efficient.ui.Formatting
import com.torn.efficient.ui.components.EmptyState

@Composable
fun EventsScreen(
    container: ServiceContainer,
    modifier: Modifier = Modifier,
) {
    val vm: EventsViewModel = viewModel { EventsViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val now = Formatting.nowMs()

    if (!container.settingsRepository().hasKey) {
        EmptyState(
            icon = Icons.Filled.Notifications,
            title = "Not signed in",
            text = "Sign in with your Torn API key to see your recent events.",
            modifier = modifier,
        )
        return
    }

    if (state.events.isEmpty() && !state.refreshing) {
        EmptyState(
            icon = Icons.Filled.Notifications,
            title = "No events yet",
            text = "Your recent events will appear here after a sync.",
            modifier = modifier,
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(state.events, key = { it.id }) { event ->
            EventRow(event = event, nowMs = now)
        }
    }
}

@Composable
private fun EventRow(event: TornEvent, nowMs: Long) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(event.text, style = MaterialTheme.typography.bodyLarge)
            Text(
                Formatting.relative(event.timestamp, nowMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
