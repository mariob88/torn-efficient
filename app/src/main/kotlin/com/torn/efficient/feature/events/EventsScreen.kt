package com.torn.efficient.feature.events

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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

@Composable
fun EventsScreen(
    container: ServiceContainer,
    modifier: Modifier = Modifier,
) {
    val vm: EventsViewModel = viewModel { EventsViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val now = Formatting.nowMs()

    Column(modifier = modifier.fillMaxSize()) {
        Text(
            "Events",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )

        if (!container.settingsRepository().hasKey) {
            Column(Modifier.padding(16.dp)) {
                Text("Sign in to see your recent events.", style = MaterialTheme.typography.bodyLarge)
            }
            return
        }

        if (state.events.isEmpty() && !state.refreshing) {
            Column(Modifier.padding(16.dp)) {
                Text("No events yet. Pull down on the status screen to sync.", style = MaterialTheme.typography.bodyLarge)
            }
            return
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.events, key = { it.id }) { event ->
                EventRow(event = event, nowMs = now)
            }
        }
    }
}

@Composable
private fun EventRow(event: TornEvent, nowMs: Long) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(event.text, style = MaterialTheme.typography.bodyLarge)
        Text(
            Formatting.relative(event.timestamp, nowMs),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}