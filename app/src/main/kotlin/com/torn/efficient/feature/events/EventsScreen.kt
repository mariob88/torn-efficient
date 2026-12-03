package com.torn.efficient.feature.events

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.ui.components.EmptyState
import com.torn.efficient.ui.rememberMinuteClock
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun EventsScreen(
    container: ServiceContainer,
    modifier: Modifier = Modifier,
) {
    val vm: EventsViewModel = viewModel { EventsViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()

    if (!container.settingsRepository().hasKey) {
        EmptyState(
            icon = Icons.Filled.Notifications,
            title = "Not signed in",
            text = "Sign in with your Torn API key to see your recent events.",
            modifier = modifier,
        )
        return
    }

    // Screen-open refresh is explicitly allowed by the performance rules and
    // also fixes late sign-in (a ViewModel created before a key existed).
    LaunchedEffect(Unit) { vm.onScreenOpened() }

    if (state.events.isEmpty()) {
        if (state.loading) {
            EventFeedSkeleton(modifier = modifier)
        } else {
            val error = state.error
            EmptyState(
                icon = if (error != null) Icons.Filled.Warning else Icons.Filled.Notifications,
                title = if (error != null) "Couldn't load events" else "No events yet",
                text = error ?: "Your recent events will appear here after a sync.",
                modifier = modifier,
                action = if (error != null) {
                    { TextButton(onClick = { vm.refresh() }) { Text("Retry") } }
                } else {
                    null
                },
            )
        }
        return
    }

    val now = rememberMinuteClock(active = true)
    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = { vm.refresh() },
        modifier = modifier.fillMaxSize(),
    ) {
        EventFeed(state = state, nowMs = now, onRetry = { vm.refresh() })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EventFeed(
    state: EventsUiState,
    nowMs: Long,
    onRetry: () -> Unit,
) {
    val days = remember(state.events, nowMs) { groupEventsByDay(state.events, nowMs) }
    // The entrance animation plays only right after the first non-empty
    // emission; afterwards the list's animateItem drives all motion.
    var animateEntrance by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(700L)
        animateEntrance = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        state.error?.let { message ->
            item(key = "error", contentType = "error") {
                ErrorBanner(message = message, onRetry = onRetry)
            }
        }
        for (day in days) {
            stickyHeader(key = "day-${day.key}", contentType = "day") {
                DayHeader(label = day.label, count = day.events.size)
            }
            itemsIndexed(
                items = day.events,
                key = { _, event -> event.id },
                contentType = { _, _ -> "event" },
            ) { index, event ->
                EventCard(
                    event = event,
                    nowMs = nowMs,
                    animateEntrance = animateEntrance,
                    staggerIndex = index,
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(200),
                        placementSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        fadeOutSpec = tween(150),
                    ),
                )
            }
        }
    }
}

/**
 * Sticky day header. The background must be the opaque screen background so
 * cards slide underneath while scrolling; keep `animateItem` off it.
 */
@Composable
private fun DayHeader(label: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.titleMedium)
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Refresh failed but cached events are still visible: thin banner with retry. */
@Composable
private fun ErrorBanner(message: String, onRetry: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.30f),
                shape = RoundedCornerShape(18.dp),
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRetry) {
            Text(text = "Retry", style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Shown while the first non-empty list is loading: 4 pulsing card slots. */
@Composable
private fun EventFeedSkeleton(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "eventsSkeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.50f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eventsSkeletonPulse",
    )
    val placeholder = MaterialTheme.colorScheme.surfaceVariant
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(4) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(104.dp)
                    .background(placeholder.copy(alpha = alpha), shape = RoundedCornerShape(22.dp)),
            )
        }
    }
}
