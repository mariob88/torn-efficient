package com.torn.efficient.feature.chaining

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.torn.efficient.core.api.ErrorMessages
import com.torn.efficient.core.api.SearchFilters
import com.torn.efficient.core.api.TornApi
import com.torn.efficient.core.api.model.UserSearchRowDto
import com.torn.efficient.core.data.ChainMapper
import com.torn.efficient.core.data.ChainWatcher
import com.torn.efficient.core.data.repo.ChainRepository
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.ChainGroup
import com.torn.efficient.core.model.ChainPlayer
import com.torn.efficient.core.model.PlayerEstimate
import com.torn.efficient.core.model.StatsSortMode
import com.torn.efficient.core.model.next
import com.torn.efficient.ui.Formatting
import com.torn.efficient.ui.browser.GameLinkHandler
import com.torn.efficient.ui.browser.GameTarget
import com.torn.efficient.ui.components.EmptyState
import com.torn.efficient.ui.components.FfBadge
import com.torn.efficient.ui.components.SectionCard
import com.torn.efficient.ui.components.StatsSortChip
import com.torn.efficient.ui.rememberClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Chaining tab (plan §4). The watcher card is the header; below it the
 * tracked players split into a READY section (manual order, drag-to-reorder
 * via the handle) and an UNAVAILABLE section (collapsed by default,
 * soonest-to-free first). Row tap attacks the player; the person icon
 * opens their profile. Legacy name-only rows stay visible with a
 * "link a player" action.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ChainScreen(
    container: ServiceContainer,
    modifier: Modifier = Modifier,
    links: GameLinkHandler,
) {
    val vm: ChainViewModel = viewModel { ChainViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val alert by vm.alertMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showAddSheet by remember { mutableStateOf(false) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var confirmDeleteUnavailable by remember { mutableStateOf(false) }
    // Enemy faction of the player's current war (persisted status snapshot),
    // used to default the sheet's Faction source to the enemy roster.
    var enemyFaction by remember { mutableStateOf<Pair<Long, String?>?>(null) }
    var linkTarget by remember { mutableStateOf<ChainPlayer?>(null) }
    var unavailableExpanded by remember { mutableStateOf(false) }
    // Stats-sort mode for the READY list (ADR-009): orders rows by the
    // third-party battle-stat estimate instead of the manual drag order.
    var readyStatsMode by rememberSaveable { mutableStateOf(StatsSortMode.OFF) }

    // Grouped lists recomputed from the observed entities on each emission.
    val ready = vm.readyTargets()
    val unavailable = vm.unavailableTargets()
    val unlinked = vm.unlinkedTargets()
    val currentReady by rememberUpdatedState(ready)
    // Stats mode re-orders the display only; the manual order stays intact.
    val readyDisplay = when (readyStatsMode) {
        StatsSortMode.DESC -> ready.sortedByDescending {
            state.ffEstimates[it.playerId?.toLong()]?.bsEstimate ?: Long.MIN_VALUE
        }
        StatsSortMode.ASC -> ready.sortedBy {
            state.ffEstimates[it.playerId?.toLong()]?.bsEstimate ?: Long.MAX_VALUE
        }
        StatsSortMode.OFF -> ready
    }
    // The sort chip only makes sense while estimates carry a stat number.
    val readyHasStats = ready.any { state.ffEstimates[it.playerId?.toLong()]?.bsEstimate != null }

    // 1 Hz local clock for the `until` countdowns (no API traffic).
    val nowMs = rememberClock(state.targets.isNotEmpty())

    // Hand-rolled drag-to-reorder state (READY rows only).
    val listState = rememberLazyListState()
    var dragTargetId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragCurrentIndex by remember { mutableIntStateOf(-1) }

    fun onDragStart(id: Long) {
        dragTargetId = id
        dragOffsetY = 0f
        dragCurrentIndex = currentReady.indexOfFirst { it.targetId == id }
    }

    fun onDragEnd() {
        dragTargetId = null
        dragOffsetY = 0f
        dragCurrentIndex = -1
    }

    fun onDrag(amountY: Float) {
        val draggedId = dragTargetId ?: return
        dragOffsetY += amountY
        val from = dragCurrentIndex
        if (from < 0) return
        val info = listState.layoutInfo.visibleItemsInfo
        val draggedInfo = info.firstOrNull { it.key == draggedId } ?: return
        val center = draggedInfo.offset + draggedInfo.size / 2 + dragOffsetY
        val targetInfo = info.firstOrNull {
            it.key != draggedId && center >= it.offset && center < it.offset + it.size
        } ?: return
        val list = currentReady
        val to = list.indexOfFirst { it.targetId == targetInfo.key }
        if (to < 0 || to == from) return
        val reordered = list.toMutableList()
        val moved = reordered.removeAt(from)
        reordered.add(to, moved)
        dragOffsetY -= targetInfo.size * (to - from).sign
        dragCurrentIndex = to
        vm.reorderReady(reordered.map { it.targetId })
    }

    LaunchedEffect(alert) {
        val message = alert ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        vm.clearAlert()
    }

    LaunchedEffect(showAddSheet) {
        if (!showAddSheet) return@LaunchedEffect
        val war = runCatching { container.statusRepository().current()?.war }.getOrNull()
        enemyFaction = warEnemyFaction(war, System.currentTimeMillis() / 1000L)
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            WatchCard(state = state, vm = vm, links = links)

            if (unlinked.isNotEmpty()) {
                LegacyLinkBanner(
                    count = unlinked.size,
                    onClick = { linkTarget = ChainMapper.fromEntity(unlinked.first()) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            if (ready.isEmpty() && unavailable.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.List,
                    title = "No targets yet",
                    text = "Add the players you'll chain on — ready ones float to the top, unavailable ones wait below.",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    action = {
                        Button(onClick = { showAddSheet = true }) { Text("Add players") }
                    },
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    if (ready.isNotEmpty()) {
                        item(key = "section-ready") {
                            SectionHeader(
                                title = "Ready (${ready.size})",
                                trailingLabel = "${ready.size + unavailable.size}/${ChainRepository.MAX_TARGETS}",
                                onDeleteAll = { confirmDeleteAll = true },
                                sortToggle = if (readyHasStats) {{
                                    StatsSortChip(
                                        mode = readyStatsMode,
                                        onCycle = { readyStatsMode = readyStatsMode.next() },
                                    )
                                }} else null,
                            )
                        }
                        items(readyDisplay, key = { it.targetId }) { player ->
                            val isDragging = dragTargetId == player.targetId
                            val rowModifier = if (isDragging) {
                                Modifier
                                    .zIndex(1f)
                                    .offset { IntOffset(0, dragOffsetY.roundToInt()) }
                            } else {
                                Modifier.animateItem()
                            }
                            ChainPlayerRow(
                                player = player,
                                group = ChainGroup.READY,
                                nowMs = nowMs,
                                ffEstimate = player.playerId?.let { state.ffEstimates[it.toLong()] },
                                modifier = rowModifier,
                                isDragging = isDragging,
                                showDragHandle = readyStatsMode == StatsSortMode.OFF,
                                onRowClick = {
                                    val pid = player.playerId
                                    if (pid != null) links.open(GameTarget.Attack(pid)) else linkTarget = player
                                },
                                onProfile = {
                                    player.playerId?.let { links.open(GameTarget.Profile(it)) }
                                },
                                onDelete = { vm.deleteTarget(player.targetId) },
                                onLink = { linkTarget = player },
                                onDragStart = { onDragStart(player.targetId) },
                                onDrag = { onDrag(it) },
                                onDragEnd = { onDragEnd() },
                            )
                        }
                    }
                    if (unavailable.isNotEmpty()) {
                        item(key = "section-unavailable") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { unavailableExpanded = !unavailableExpanded }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Unavailable (${unavailable.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { confirmDeleteUnavailable = true }) {
                                    Text(
                                        text = "Delete all",
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                Icon(
                                    imageVector = if (unavailableExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                    contentDescription = if (unavailableExpanded) "Collapse" else "Expand",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (unavailableExpanded) {
                            items(unavailable, key = { it.targetId }) { player ->
                                ChainPlayerRow(
                                    player = player,
                                    group = ChainGroup.UNAVAILABLE,
                                    nowMs = nowMs,
                                    ffEstimate = player.playerId?.let { state.ffEstimates[it.toLong()] },
                                    modifier = Modifier,
                                    isDragging = false,
                                    onRowClick = {
                                        val pid = player.playerId
                                        if (pid != null) links.open(GameTarget.Attack(pid)) else linkTarget = player
                                    },
                                    onProfile = {
                                        player.playerId?.let { links.open(GameTarget.Profile(it)) }
                                    },
                                    onDelete = { vm.deleteTarget(player.targetId) },
                                    onLink = { linkTarget = player },
                                    onDragStart = {},
                                    onDrag = {},
                                    onDragEnd = {},
                                )
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 72.dp),
        )

        androidx.compose.material3.ExtendedFloatingActionButton(
            onClick = { showAddSheet = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("Add players") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        )
    }

    if (showAddSheet) {
        AddPlayersSheet(
            api = container.api(),
            initialSearchFiltersJson = container.settingsRepository().chainLastSearchFilters,
            onPersistSearchFilters = { container.settingsRepository().chainLastSearchFilters = it },
            enemyFactionId = enemyFaction?.first,
            enemyFactionName = enemyFaction?.second,
            onDismiss = { showAddSheet = false },
            onImport = { players ->
                // The ViewModel reports the outcome (incl. cap skips) via the
                // alert snackbar and refreshes statuses in the background.
                vm.importPlayers(players)
                showAddSheet = false
            },
        )
    }

    linkTarget?.let { target ->
        LinkPlayerSheet(
            api = container.api(),
            target = target,
            onAttach = { targetId, playerId -> vm.attachPlayer(targetId, playerId) },
            onDismiss = { linkTarget = null },
        )
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Delete all targets?") },
            text = { Text("This removes every player from your chain list. This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteAllTargets()
                        confirmDeleteAll = false
                    },
                ) {
                    Text("Delete all", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }) { Text("Cancel") }
            },
        )
    }

    if (confirmDeleteUnavailable) {
        AlertDialog(
            onDismissRequest = { confirmDeleteUnavailable = false },
            title = { Text("Delete all unavailable targets?") },
            text = {
                Text(
                    "This removes all ${unavailable.size} unavailable " +
                        "${if (unavailable.size == 1) "player" else "players"} " +
                        "(hospital, jail, traveling…). Ready players stay."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteUnavailableTargets()
                        confirmDeleteUnavailable = false
                    },
                ) {
                    Text("Delete all", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteUnavailable = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    onDeleteAll: (() -> Unit)? = null,
    trailingLabel: String? = null,
    sortToggle: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        if (trailingLabel != null) {
            Text(
                text = trailingLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
        if (sortToggle != null) {
            Box(modifier = Modifier.padding(end = 8.dp)) { sortToggle() }
        }
        if (onDeleteAll != null) {
            TextButton(onClick = onDeleteAll) {
                Text("Delete all", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/**
 * One tracked player. READY rows carry a drag handle (long lists reorder by
 * dragging it); UNAVAILABLE rows have none — they float soonest-to-free.
 * Tapping a linked row attacks; the person icon opens the profile; a
 * name-only legacy row offers "Link player" instead.
 */
@Composable
private fun ChainPlayerRow(
    player: ChainPlayer,
    group: ChainGroup,
    nowMs: Long,
    ffEstimate: PlayerEstimate? = null,
    modifier: Modifier = Modifier,
    isDragging: Boolean,
    showDragHandle: Boolean = true,
    onRowClick: () -> Unit,
    onProfile: () -> Unit,
    onDelete: () -> Unit,
    onLink: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isDragging) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surface,
                )
                .clickable(onClickLabel = "Attack ${player.name}", onClick = onRowClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (group == ChainGroup.READY && showDragHandle) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .pointerInput(player.targetId) {
                            detectDragGestures(
                                onDragStart = { onDragStart() },
                                onDragEnd = { onDragEnd() },
                                onDragCancel = { onDragEnd() },
                            ) { change, dragAmount ->
                                change.consume()
                                onDrag(dragAmount.y)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = "Drag to reorder",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = player.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    player.level?.let { level ->
                        Text(
                            text = "Lv $level",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
                val sub = chainPlayerSubLine(player, nowMs)
                if (sub.isNotEmpty() || ffEstimate?.fairFight != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (sub.isNotEmpty()) {
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (group == ChainGroup.UNAVAILABLE) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        ffEstimate?.let { estimate ->
                            FfBadge(estimate, modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }
                val lastAction = listOfNotNull(
                    player.lastActionStatus,
                    player.lastActionAt?.let { Formatting.relative(it, nowMs) },
                ).joinToString(" · ")
                if (lastAction.isNotEmpty()) {
                    Text(
                        text = lastAction,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (player.playerId == null) {
                    Text(
                        text = "Name only — not linked to a Torn player",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (player.playerId == null) {
                TextButton(onClick = onLink) { Text("Link player") }
            } else {
                IconButton(onClick = onProfile) {
                    Icon(Icons.Filled.Person, contentDescription = "Profile")
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Remove",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
}

/**
 * The row's secondary line: cached status, faction and free-in countdown.
 * The third-party FairFight estimate renders as the [FfBadge] box next to it
 * (ADR-009), not as text here. Internal for unit tests.
 */
internal fun chainPlayerSubLine(player: ChainPlayer, nowMs: Long): String =
    buildList {
        player.state?.let { add(it) }
        player.factionId?.let { add("Faction #$it") }
        Formatting.countdownFrom(player.until, nowMs)?.let { add("free in $it") }
    }.joinToString(" · ")

@Composable
private fun LegacyLinkBanner(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick, modifier = modifier) {
        Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            if (count == 1) {
                "1 legacy target needs a player id — tap to link"
            } else {
                "$count legacy targets need player ids — tap to link"
            }
        )
    }
}

/** Search Torn by name (or bare id) and attach the match to a legacy row. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LinkPlayerSheet(
    api: TornApi,
    target: ChainPlayer,
    onAttach: (targetId: Long, playerId: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember(target.targetId) { mutableStateOf(target.name) }
    var matches by remember(target.targetId) { mutableStateOf<List<UserSearchRowDto>>(emptyList()) }
    var searching by remember(target.targetId) { mutableStateOf(false) }
    var error by remember(target.targetId) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun search() {
        val q = query.trim()
        if (q.isBlank()) return
        searching = true
        error = null
        scope.launch {
            try {
                val directId = parsePlayerIdInput(q)
                if (directId != null && q.toLongOrNull() == null) {
                    // A pasted URL: resolve straight to that id.
                    val profile = api.getUserBasic(directId)
                    if (profile != null) {
                        onAttach(target.targetId, directId.toInt())
                        onDismiss()
                        return@launch
                    }
                }
                val response = api.searchUsers(SearchFilters.Query(name = q))
                matches = response.search.orEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = ErrorMessages.forRefresh(e)
                matches = emptyList()
            } finally {
                searching = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                text = "Link \"${target.name}\" to a Torn player",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.size(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Player name, id or URL") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { search() }, enabled = query.isNotBlank() && !searching) {
                    if (searching) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp))
                    } else {
                        Text("Search")
                    }
                }
            }
            error?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
            Spacer(Modifier.size(8.dp))
            matches.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            row.id?.toInt()?.let { pid ->
                                onAttach(target.targetId, pid)
                                onDismiss()
                            }
                        }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = row.name.orEmpty().ifBlank { "Player ${row.id ?: "?"}" },
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    row.level?.let {
                        Text("Lv $it", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Spacer(Modifier.size(16.dp))
        }
    }
}

/**
 * The watcher card (plan §4/§5.7): Start/Stop, poll-interval chips (10/15/30 s),
 * and a live countdown while watching. The countdown is interpolated locally —
 * one tick per second from [rememberClock], no API calls. The chain status
 * line opens the in-game faction chain page.
 */
@Composable
private fun WatchCard(state: ChainUiState, vm: ChainViewModel, links: GameLinkHandler) {
    val watching = state.watchFactionId > 0
    // Elapsed-realtime clock for smooth local interpolation of the countdown.
    val clockOffset = remember { android.os.SystemClock.elapsedRealtime() - System.currentTimeMillis() }
    val nowMs = rememberClock(watching)
    val nowElapsed = if (watching) nowMs + clockOffset else 0L

    SectionCard(
        title = "Chain watcher",
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        if (watching) {
            val chain = state.chain
            if (chain != null) {
                val remainingSeconds = chain.timeoutSeconds -
                    ((nowElapsed - chain.fetchedAtElapsed) / 1000L)
                Text(
                    text = if (remainingSeconds > 0) {
                        "Chain running — ${Formatting.duration(remainingSeconds)} left"
                    } else {
                        "Chain idle — watching for the next one (idle cadence)"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.clickable(
                        onClickLabel = "Open faction chain",
                        onClick = { links.open(GameTarget.FactionChain) },
                    ),
                )
                Text(
                    text = "x${chain.current}/${chain.max} · faction ${chain.factionId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text("Fetching chain state…", style = MaterialTheme.typography.bodyMedium)
            }
            if (state.rateLimited) {
                Text(
                    text = "Rate limited — backing off (15→30→60 s).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        } else {
            Text(
                text = if (state.myFactionId > 0) {
                    "Watch your faction's chain: get threshold alerts at 1:30 / 1:00 / 0:30 remaining and when it ends."
                } else {
                    "You are not in a faction — the watcher needs one to monitor."
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (watching) {
                OutlinedButton(onClick = { vm.stopWatch() }) { Text("Stop") }
            } else {
                Button(
                    onClick = { vm.startWatch(state.myFactionId, state.pollIntervalMs) },
                    enabled = state.myFactionId > 0,
                ) { Text("Start") }
            }
            IntervalChips(
                selectedMs = state.pollIntervalMs,
                onSelect = { vm.setInterval(it) },
            )
            IconButton(onClick = { vm.refresh() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh statuses")
            }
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

