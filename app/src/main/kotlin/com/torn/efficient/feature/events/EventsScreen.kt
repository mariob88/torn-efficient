package com.torn.efficient.feature.events

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.ForumCategory
import com.torn.efficient.core.model.ForumThread
import com.torn.efficient.core.model.TornEvent
import com.torn.efficient.ui.browser.LocalGameLinks
import com.torn.efficient.ui.components.EmptyState
import com.torn.efficient.ui.rememberMinuteClock
import kotlinx.coroutines.launch

// --- Pure deck math (no Compose; the contract lives here) ---------------------

/** Per-card deck transform: [offset] in px, [scale] uniform, [rotation] in degrees. */
private data class CardTransform(
    val offset: Float,
    val scale: Float,
    val alpha: Float,
    val rotation: Float,
)

// Resting deck: the front card sits on top, and the two cards behind it sit
// directly underneath with only a thin bottom edge peeking out — the deck reads
// as one card with a stack behind it, not as three readable cards. [k] is the
// card's position relative to the front card.
private const val EDGE1 = 0.30f       // bottom edge of the second card, × step
private const val EDGE2 = 0.60f       // bottom edge of the third card, × step
private const val BACK_ALPHA1 = 0.85f // keep the peeking edges clearly visible
private const val BACK_ALPHA2 = 0.55f

private fun restTransform(k: Int, s: Float): CardTransform? = when (k) {
    // At rest only the front card is visible. The cards behind sit exactly
    // underneath it with zero alpha, so they never leak around the edges of a
    // shorter front card; the deck is hinted by thin edges drawn under the
    // front card (see StackEdges). They still animate in on a swipe.
    0 -> CardTransform(0f, 1f, 1f, 0f)
    1, 2 -> CardTransform(0f, 1f, 0f, 0f)
    else -> null
}

/**
 * Deck while the front card is dragged [n] steps (n < 0: pulling toward the
 * next card, n > 0: toward the previous one). Back cards follow with a
 * parallax; the previous card slides in from above as you pull down.
 */
private fun dragTransform(k: Int, n: Float, s: Float): CardTransform? = when (k) {
    0 -> CardTransform(n * s, 1f, 1f, (-n * 2.5f).coerceIn(-8f, 8f))
    1 -> {
        // Pulling up lifts this card out of its edge slot to the front.
        val up = (-n).coerceIn(0f, 1f)
        CardTransform(
            offset = EDGE1 * s * (1f - up),
            scale = 1f,
            alpha = BACK_ALPHA1 + (1f - BACK_ALPHA1) * up,
            rotation = 0f,
        )
    }
    2 -> {
        // Follows the next card up one slot as the drag progresses.
        val up = (-n).coerceIn(0f, 1f)
        CardTransform(
            offset = EDGE2 * s + (EDGE1 - EDGE2) * s * up,
            scale = 1f,
            alpha = BACK_ALPHA2 + (BACK_ALPHA1 - BACK_ALPHA2) * up,
            rotation = 0f,
        )
    }
    -1 -> if (n <= 0f) null else {
        val t = n.coerceIn(0f, 1f)
        CardTransform((-1f + 0.8f * t) * s, 1f - 0.06f * t, 0.70f * t, 0f)
    }
    else -> null
}

/**
 * Deck mid-commit from [from] to [to] at progress [p] (0..1), released at
 * [startN] steps. Forward: the old front card exits up and fades; the stack
 * glides up into place. Backward: the old front card settles into the stack
 * and the previous card slides down to the front. Everything starts exactly
 * where the drag left it.
 */
private fun commitTransform(
    i: Int,
    from: Int,
    to: Int,
    p: Float,
    startN: Float,
    s: Float,
): CardTransform? {
    val kFrom = i - from
    val kTo = i - to
    if (kFrom !in -1..3 || kTo !in -1..3) return null
    val end = when {
        kFrom == 0 && to > from -> CardTransform(-1.6f * s, 1.05f, 0f, 7f) // exits up
        kTo == 3 -> CardTransform(2.8f * s, 0.84f, 0f, 0f)                // falls out below
        else -> restTransform(kTo, s) ?: return null
    }
    val start = dragTransform(kFrom, startN, s) ?: CardTransform(end.offset, end.scale, 0f, 0f)
    return CardTransform(
        offset = start.offset + (end.offset - start.offset) * p,
        scale = start.scale + (end.scale - start.scale) * p,
        alpha = start.alpha + (end.alpha - start.alpha) * p,
        rotation = start.rotation + (end.rotation - start.rotation) * p,
    )
}

/** Transform of card [i] given the deck's current mode. */
private fun transformFor(
    i: Int,
    active: CommitState?,
    index: Int,
    progress: Float,
    drag: Float,
    s: Float,
): CardTransform? = if (active != null) {
    commitTransform(i, active.from, active.to, progress, active.startN, s)
} else if (drag != 0f) {
    dragTransform(i - index, drag / s, s)
} else {
    restTransform(i - index, s)
}

/** Commit in flight: the front card moves [from] → [to], released at [startN] steps. */
private data class CommitState(val from: Int, val to: Int, val startN: Float)

// --- Screen ---------------------------------------------------------------------

@Composable
fun EventsScreen(
    container: ServiceContainer,
    modifier: Modifier = Modifier,
    vm: EventsViewModel = viewModel { EventsViewModel(container) },
) {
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
            EventDeckSkeleton(modifier = modifier)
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
    Column(modifier = modifier.fillMaxSize()) {
        state.error?.let { message ->
            ErrorBanner(message = message, onRetry = { vm.refresh() })
        }
        if (state.unseenEvents > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Notifications,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${state.unseenEvents} unseen ${if (state.unseenEvents == 1) "event" else "events"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // The card deck stays pinned at the top. It wraps the front card's
        // height (no fixed box), so the forum section starts right below it.
        EventDeck(
            events = state.events,
            nowMs = now,
            refreshing = state.refreshing,
            onRefresh = { vm.refresh() },
            modifier = Modifier.fillMaxWidth(),
        )
        // A little breathing room between the deck's peeking edges and the
        // forum section.
        Spacer(Modifier.height(8.dp))
        // Forum threads feed below the event deck: category tabs + list.
        ForumSection(
            threads = state.forumThreads,
            categories = state.forumCategories,
            selectedTab = state.selectedForumTab,
            nowMs = now,
            onTabSelect = { vm.selectForumTab(it) },
            onThreadClick = { vm.openForumThread(it) },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }

    state.selectedForumThread?.let { threadId ->
        state.forumReader?.let { reader ->
            ForumThreadReader(
                reader = reader,
                categories = state.forumCategories,
                nowMs = now,
                onDismiss = { vm.closeForumThread() },
                onPrevPage = { vm.readerPrevPage() },
                onNextPage = { vm.readerNextPage() },
                onGoTop = { vm.goReaderToTop() },
                onGoBottom = { vm.goReaderToBottom() },
            )
        }
    }
}

/**
 * Swipeable card deck: the front card is interactive; two more cards are
 * stacked below it. Pull up to reveal the next card, pull down to go back
 * (on the first card, pulling down refreshes). No wrap-around at either end.
 */
@Composable
private fun EventDeck(
    events: List<TornEvent>,
    nowMs: Long,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var index by remember { mutableIntStateOf(0) }
    var dragPx by remember { mutableFloatStateOf(0f) }
    var settling by remember { mutableStateOf(false) }
    var commit by remember { mutableStateOf<CommitState?>(null) }
    // The rest-front card's measured height (px). The deck Box pins this as its
    // minimum height: during a drag the front card is drawn without the stack
    // edges, so without the pin the Box (and the forum section below it)
    // would jump by the edges' height mid-gesture.
    var restHeightPx by remember { mutableIntStateOf(0) }

    // Per-frame progress is carried by Animatables whose snapshot-backed value
    // is read in composition (see StatBar.kt for the established pattern).
    val settleAnim = remember { Animatable(0f) }
    val commitAnim = remember { Animatable(0f) }

    val deckSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    val stepPx = with(LocalDensity.current) { 28.dp.toPx() }
    val restHeightDp = with(LocalDensity.current) { restHeightPx.toDp() }
    val thresholdPx = with(LocalDensity.current) { 90.dp.toPx() }

    // A refresh may return a shorter list; keep the front card in range.
    LaunchedEffect(events) {
        index = index.coerceIn(0, (events.size - 1).coerceAtLeast(0))
    }

    val active = commit

    fun springBack() {
        settling = true
        scope.launch {
            try {
                settleAnim.snapTo(dragPx)
                settleAnim.animateTo(0f, deckSpring)
            } finally {
                settling = false
                dragPx = 0f
            }
        }
    }

    fun commitTo(target: Int, releasedN: Float) {
        commit = CommitState(index, target, releasedN)
        scope.launch {
            try {
                commitAnim.snapTo(0f)
                commitAnim.animateTo(1f, deckSpring)
                index = target
            } finally {
                // Always leave the commit state, even if the animation was
                // interrupted: otherwise the whole deck stays non-interactive.
                commit = null
                dragPx = 0f
            }
        }
    }

    fun onRelease(dy: Float) {
        // Read the live index: the gesture detector outlives recompositions, so
        // a captured canPrev/canNext would go stale after the first swipe.
        val canNext = index < events.size - 1
        val canPrev = index > 0
        when {
            canNext && dy <= -thresholdPx -> commitTo(index + 1, dy / stepPx)
            canPrev && dy >= thresholdPx -> commitTo(index - 1, dy / stepPx)
            !canPrev && dy >= thresholdPx * 0.5f -> {
                // Pulled down on the first card: that's a refresh.
                springBack()
                onRefresh()
            }
            else -> springBack()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${(if (active != null) active.to else index) + 1} of ${events.size}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        // Quick way back to the first event once the deck has moved on.
        if (index > 0 && active == null) {
            TextButton(onClick = { index = 0 }, enabled = !settling) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowUp,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(2.dp))
                Text("Latest", style = MaterialTheme.typography.labelMedium)
            }
        }
        if (refreshing) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(8.dp))
        }
        IconButton(onClick = onRefresh, enabled = !refreshing) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = "Refresh events",
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = restHeightDp)
            // The deck draws above the forum section below it: while the front
            // card is dragged down it overlaps the tabs and posts, and it must
            // stay on top instead of sliding behind them.
            .zIndex(1f)
            // One stable gesture detector for the whole deck. Keeping it off the
            // cards means a commit never tears it down mid-gesture, so a fast
            // second swipe can't be orphaned and wedge the deck for good.
            .pointerInput(events.size) {
                var dy = 0f
                var ignoring = false
                detectVerticalDragGestures(
                    onDragStart = {
                        // Ignore swipes that begin while a commit/settle is still
                        // animating; the deck settles first.
                        ignoring = settling || commit != null
                        dy = 0f
                    },
                    onVerticalDrag = { change, delta ->
                        change.consume()
                        if (!ignoring) {
                            dy += delta
                            val canNext = index < events.size - 1
                            val canPrev = index > 0
                            val upper = if (canNext) -thresholdPx * 2.5f else -thresholdPx * 0.35f
                            val lower = if (canPrev || index == 0) thresholdPx * 2.5f else thresholdPx * 0.35f
                            dragPx = dy.coerceIn(upper, lower)
                        }
                    },
                    onDragEnd = {
                        if (ignoring) dragPx = 0f else onRelease(dragPx)
                    },
                    onDragCancel = {
                        if (ignoring) dragPx = 0f else springBack()
                    },
                )
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        val range = if (active != null) {
            (minOf(active.from, active.to) - 1)..(maxOf(active.from, active.to) + 3)
        } else {
            (index - 1)..(index + 2)
        }
        val progress = if (active != null) commitAnim.value else 0f
        val drag = if (settling) settleAnim.value else dragPx
        val restFront = active == null && !settling && dragPx == 0f
        range.filter { it in events.indices }.forEach { i ->
            val t = transformFor(i, active, index, progress, drag, stepPx)
                ?: return@forEach
            // Back cards are invisible at rest; their content only fades in as
            // the card rises out of the stack into the front slot.
            val contentAlpha = when {
                active == null && i == index -> 1f
                restFront -> 0f
                else -> (1f - t.offset / (EDGE1 * stepPx)).coerceIn(0f, 1f)
            }
            // Keep cards behind the front strictly below it in z, even when
            // they share an offset (rest) — otherwise a later-composed back
            // card would draw over the front.
            val k = i - index
            val z = if (k > 0) {
                10f - k - (t.offset / stepPx).coerceAtLeast(0f)
            } else {
                10f - t.offset / stepPx
            }
            val cardModifier = Modifier
                .fillMaxWidth()
                .zIndex(z)
                .graphicsLayer {
                    translationY = t.offset
                    scaleX = t.scale
                    scaleY = t.scale
                    alpha = t.alpha
                    rotationZ = t.rotation
                }
            if (restFront && i == index) {
                Column(
                    modifier = cardModifier.onSizeChanged { restHeightPx = it.height },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (index > 0) {
                        StackEdges(atTop = true)
                        Spacer(Modifier.height(3.dp))
                    }
                    EventCard(
                        event = events[i],
                        nowMs = nowMs,
                        interactive = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (index < events.size - 1) {
                        Spacer(Modifier.height(4.dp))
                        StackEdges(atTop = false)
                    }
                }
            } else {
                EventCard(
                    event = events[i],
                    nowMs = nowMs,
                    interactive = false,
                    contentAlpha = contentAlpha,
                    modifier = cardModifier,
                )
            }
        }
    }
}

/**
 * Thin edges peeking out above or below the front card so the deck reads as a
 * stack while only the main card is visible. Top edges mean there are cards
 * before this one; bottom edges mean there are cards after it.
 */
@Composable
private fun StackEdges(atTop: Boolean) {
    val edge = MaterialTheme.colorScheme.surfaceVariant
    val shape = if (atTop) {
        RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
    } else {
        RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (atTop) {
            // The card two back is above the immediate previous one, so it is
            // drawn first, slightly narrower and dimmer.
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .height(5.dp)
                    .background(edge.copy(alpha = 0.45f), shape),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.93f)
                    .height(5.dp)
                    .background(edge.copy(alpha = 0.65f), shape),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.93f)
                    .height(5.dp)
                    .background(edge.copy(alpha = 0.65f), shape),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .height(5.dp)
                    .background(edge.copy(alpha = 0.45f), shape),
            )
        }
    }
}

/** Refresh failed but cached events are still visible: thin banner with retry. */
@Composable
private fun ErrorBanner(message: String, onRetry: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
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

/** Shown while the first deck is loading: the three stacked slots, pulsing. */
@Composable
private fun EventDeckSkeleton(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "eventsSkeleton")
    val pulse by transition.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eventsSkeletonPulse",
    )
    val placeholder = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        listOf(
            Triple(0f, 1f, 1f),
            Triple(1f, 0.94f, 0.70f),
            Triple(2f, 0.88f, 0.45f),
        ).forEach { (k, scale, weight) ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(170.dp)
                    .background(placeholder, shape = RoundedCornerShape(22.dp))
                    .graphicsLayer {
                        translationY = k * 28f
                        scaleX = scale
                        scaleY = scale
                        alpha = pulse * weight
                    },
            )
        }
    }
}

/**
 * Forum threads section below the event deck. A row of category tabs filters
 * the list: "Latest" shows the global feed, each category tab shows only the
 * threads of that forum. Threads are ordered by creation date, newest first.
 * Tapping a card opens the thread in a floating reader window.
 */
@Composable
private fun ForumSection(
    threads: List<ForumThread>,
    categories: List<ForumCategory>,
    selectedTab: Int,
    nowMs: Long,
    onTabSelect: (Int) -> Unit,
    onThreadClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Tab 0 = "Latest" (global feed); every other tab is one category, and
    // its tab value is the category ID (the API's IDs are not contiguous).
    val tabRow = if (categories.isEmpty()) {
        TabRow(
            selectedTabIndex = 0,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Tab(
                selected = true,
                onClick = { onTabSelect(0) },
                text = { Text("Latest") },
            )
        }
    } else {
        // The "Latest" tab sits at index 0; category tabs follow in order.
        val categoryIndex = categories.indexOfFirst { it.id == selectedTab }
        val selectedIndex = if (categoryIndex < 0) 0 else categoryIndex + 1
        ScrollableTabRow(
            selectedTabIndex = selectedIndex,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { onTabSelect(0) },
                text = { Text("Latest") },
            )
            categories.forEach { category ->
                Tab(
                    selected = selectedTab == category.id,
                    onClick = { onTabSelect(category.id) },
                    text = { Text(category.title) },
                )
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        tabRow
        if (threads.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No threads here yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                threads.forEach { thread ->
                    ForumThreadCard(
                        thread = thread,
                        nowMs = nowMs,
                        onClick = { onThreadClick(thread.id) },
                        links = LocalGameLinks.current,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
