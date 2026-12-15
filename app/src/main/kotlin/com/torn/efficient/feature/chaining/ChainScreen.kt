package com.torn.efficient.feature.chaining

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.torn.efficient.core.data.ChainWatcher
import com.torn.efficient.core.data.db.ChainTargetEntity
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.ui.Formatting
import com.torn.efficient.ui.browser.GameLinkHandler
import com.torn.efficient.ui.browser.GameTarget
import com.torn.efficient.ui.components.EmptyState
import com.torn.efficient.ui.components.SectionCard
import com.torn.efficient.ui.rememberClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ChainScreen(
    container: ServiceContainer,
    modifier: Modifier = Modifier,
    links: GameLinkHandler,
) {
    val vm: ChainViewModel = viewModel { ChainViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = "Open faction chain", onClick = { links.open(GameTarget.FactionChain) }),
        ) {
            SectionCard(title = "Current position") {
                Text("x${state.currentPosition}", style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { vm.advance() }, enabled = state.targets.isNotEmpty()) {
                        Text("Advance")
                    }
                    OutlinedButton(onClick = { vm.reset() }) { Text("Reset") }
                }
                Text(
                    "Advance when you finish a target; the counter tracks how far along you are.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        WatchCard(state = state, vm = vm)

        if (state.targets.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.Build,
                title = "No targets yet",
                text = "Add the targets you'll chain on, in the order you'll fight them.",
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.targets, key = { it.id }) { target ->
                    TargetRow(
                        target = target,
                        active = target.id == state.activeId,
                        onActivate = { vm.setActive(target.id) },
                        onDelete = { vm.deleteTarget(target.id) },
                        links = links,
                        container = container,
                    )
                }
            }
        }

        SectionCard(title = "New target") {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Target name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    vm.addTarget(name, notes)
                    name = ""; notes = ""
                },
                enabled = name.isNotBlank(),
            ) { Text("Add target") }
        }
    }
}

@Composable
private fun TargetRow(
    target: ChainTargetEntity,
    active: Boolean,
    onActivate: () -> Unit,
    onDelete: () -> Unit,
    links: GameLinkHandler,
    container: ServiceContainer,
) {
    var searching by remember { mutableStateOf(false) }
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .clickable(
                    onClickLabel = "Search and attack ${target.name}",
                    onClick = {
                        if (searching) return@clickable
                        searching = true
                        container.scope().launch {
                            try {
                                // TODO: Implement user search via API
                                // For now, just show a toast that this requires API integration.
                                // The scope runs off the main thread, so hop back before toasting.
                                withContext(Dispatchers.Main) {
                                    android.widget.Toast.makeText(
                                        context,
                                        "Search for '${target.name}' not yet implemented",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            } finally {
                                searching = false
                            }
                        }
                    }
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    target.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
                target.notes?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (active) {
                    Text("active", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (!active) {
                TextButton(onClick = onActivate) { Text("Set active") }
            }
            IconButton(onClick = onDelete) {
                Icon(imageVector = Icons.Filled.Delete, contentDescription = "Delete")
            }
        }
    }
}

/**
 * The watcher card (plan §5.7): Start/Stop, poll-interval chips (10/15/30 s),
 * and a live countdown while watching. The countdown is interpolated locally —
 * one tick per second from [rememberClock], no API calls.
 */
@Composable
private fun WatchCard(state: ChainUiState, vm: ChainViewModel) {
    val watching = state.watchFactionId > 0
    // Elapsed-realtime clock for smooth local interpolation of the countdown.
    val clockOffset = remember { android.os.SystemClock.elapsedRealtime() - System.currentTimeMillis() }
    val nowMs = rememberClock(watching)
    val nowElapsed = if (watching) nowMs + clockOffset else 0L

    SectionCard(title = "Chain watcher") {
        if (watching) {
            val chain = state.chain
            if (chain != null) {
                val remainingSeconds = chain.timeoutSeconds -
                    ((nowElapsed - chain.fetchedAtElapsed) / 1000L)
                Text(
                    if (remainingSeconds > 0) {
                        "Chain running — ${Formatting.duration(remainingSeconds)} left"
                    } else {
                        "Chain idle — watching for the next one"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    "x${chain.current}/${chain.max} · faction ${chain.factionId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text("Fetching chain state…", style = MaterialTheme.typography.bodyMedium)
            }
            if (state.rateLimited) {
                Text(
                    "Rate limited — backing off (15→30→60 s).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        } else {
            Text(
                if (state.myFactionId > 0) {
                    "Watch your faction's chain: get threshold alerts at 1:30 / 1:00 / 0:30 remaining and when it ends."
                } else {
                    "You are not in a faction — the watcher needs one to monitor."
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (watching) {
                OutlinedButton(onClick = { vm.stopWatch() }) { Text("Stop") }
            } else {
                Button(
                    onClick = { vm.startWatch(state.myFactionId, state.pollIntervalMs) },
                    enabled = state.myFactionId > 0,
                ) { Text("Start") }
            }
            // Interval chips: only meaningful while watching (or seeding the next start).
            IntervalChips(
                selectedMs = state.pollIntervalMs,
                onSelect = { vm.setInterval(it) },
            )
        }
    }
}

@Composable
private fun IntervalChips(selectedMs: Long, onSelect: (Long) -> Unit) {
    val options = listOf(
        ChainWatcher.MIN_INTERVAL_MS to "10s",
        ChainWatcher.DEFAULT_INTERVAL_MS to "15s",
        ChainWatcher.MAX_INTERVAL_MS to "30s",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (ms, label) ->
            FilterChip(
                selected = selectedMs == ms,
                onClick = { onSelect(ms) },
                label = { Text(label) },
            )
        }
    }
}