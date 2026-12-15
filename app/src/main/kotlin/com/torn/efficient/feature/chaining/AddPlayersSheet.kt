package com.torn.efficient.feature.chaining

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.torn.efficient.core.api.ApiResponseException
import com.torn.efficient.core.api.ErrorMessages
import com.torn.efficient.core.api.SearchFilters
import com.torn.efficient.core.api.TornApi
import com.torn.efficient.core.api.model.UserSearchRowDto
import com.torn.efficient.core.data.ChainMapper
import com.torn.efficient.core.data.db.ChainOrigin
import com.torn.efficient.core.model.ChainPlayer
import com.torn.efficient.core.model.WarInfo
import com.torn.efficient.ui.rememberClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private enum class AddSource(val label: String) {
    MY_LISTS("My lists"),
    FACTION("Faction"),
    ADVANCED("Search"),
    BY_ID("By id / URL"),
}

/**
 * Add-players import sheet (plan §5.7): pull chaining targets from the
 * caller's Torn Targets/Enemies lists, a faction's member roster, or a
 * single player id / pasted profile URL. Import merges by player id, so
 * re-importing a player updates their row instead of duplicating it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddPlayersSheet(
    api: TornApi,
    onDismiss: () -> Unit,
    onImport: (List<ChainPlayer>) -> Unit,
    initialSearchFiltersJson: String = "",
    onPersistSearchFilters: (String) -> Unit = {},
    enemyFactionId: Long? = null,
    enemyFactionName: String? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        AddPlayersContent(
            api = api,
            onImport = onImport,
            initialSearchFiltersJson = initialSearchFiltersJson,
            onPersistSearchFilters = onPersistSearchFilters,
            enemyFactionId = enemyFactionId,
            enemyFactionName = enemyFactionName,
        )
    }
}

@Composable
private fun AddPlayersContent(
    api: TornApi,
    onImport: (List<ChainPlayer>) -> Unit,
    initialSearchFiltersJson: String,
    onPersistSearchFilters: (String) -> Unit,
    enemyFactionId: Long?,
    enemyFactionName: String?,
) {
    var source by remember { mutableStateOf(AddSource.MY_LISTS) }

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = "Add players",
            style = MaterialTheme.typography.titleLarge,
        )
        Spacer(Modifier.size(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            AddSource.entries.forEach { s ->
                FilterChip(
                    selected = source == s,
                    onClick = { source = s },
                    label = { Text(s.label) },
                )
            }
        }
        Spacer(Modifier.size(12.dp))
        when (source) {
            AddSource.MY_LISTS -> MyListsSource(api = api, onImport = onImport)
            AddSource.FACTION -> FactionSource(
                api = api,
                onImport = onImport,
                enemyFactionId = enemyFactionId,
                enemyFactionName = enemyFactionName,
            )
            AddSource.ADVANCED -> AdvancedSearchSource(
                api = api,
                initialJson = initialSearchFiltersJson,
                onPersistFilters = onPersistSearchFilters,
                onImport = onImport,
            )
            AddSource.BY_ID -> ByIdSource(api = api, onImport = onImport)
        }
        Spacer(Modifier.size(16.dp))
    }
}

/**
 * Enemy faction to auto-load in the Faction source when the player's
 * faction is currently at war. Running ⇔ `end == null` and not merely
 * scheduled (same predicate as FactionWarWindow); finished/scheduled
 * wars and missing opponent ids yield null.
 */
internal fun warEnemyFaction(war: WarInfo?, nowSeconds: Long): Pair<Long, String?>? {
    val opponentId = war?.opponentId ?: return null
    if (opponentId <= 0L || war.end != null) return null
    val start = war.start
    if (start != null && start > nowSeconds) return null
    return opponentId to war.opponentName
}

/** Select-all toggle: clears when everything is already selected, else selects all rows. */
internal fun toggleSelectAll(selected: Set<Int>, allIds: List<Int>): Set<Int> =
    if (allIds.isNotEmpty() && selected.containsAll(allIds.toSet())) emptySet() else allIds.toSet()

/** A selectable row in an import source list. */
private data class PickablePlayer(
    val playerId: Int,
    val name: String,
    val subtitle: String,
    val player: ChainPlayer,
)

@Composable
private fun PlayerPicker(
    rows: List<PickablePlayer>,
    loading: Boolean,
    importLabel: String,
    onImport: (List<ChainPlayer>) -> Unit,
    selectionKey: Any = rows,
    importing: Boolean = false,
    emptyText: String = "Nothing to pick here yet.",
    footer: @Composable () -> Unit = {},
) {
    var selected by key(selectionKey) { remember { mutableStateOf<Set<Int>>(emptySet()) } }
    if (loading) {
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    if (rows.isEmpty()) {
        Text(
            text = emptyText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val allSelected = rows.all { it.playerId in selected }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        TextButton(
            onClick = { selected = toggleSelectAll(selected, rows.map { it.playerId }) },
            enabled = !importing,
        ) {
            Text(if (allSelected) "Deselect all" else "Select all (${rows.size})")
        }
    }
    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
        items(rows, key = { it.playerId }) { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        selected = if (row.playerId in selected) selected - row.playerId else selected + row.playerId
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = row.playerId in selected,
                    onCheckedChange = { checked ->
                        selected = if (checked) selected + row.playerId else selected - row.playerId
                    },
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (row.subtitle.isNotEmpty()) {
                        Text(
                            text = row.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
    footer()
    Spacer(Modifier.size(12.dp))
    Button(
        onClick = {
            onImport(rows.filter { it.playerId in selected }.map { it.player })
        },
        enabled = selected.isNotEmpty() && !importing,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (importing) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Fetching statuses…")
        } else {
            Text(if (selected.isEmpty()) importLabel else "$importLabel (${selected.size})")
        }
    }
}

@Composable
private fun ErrorText(error: String?) {
    error?.let {
        Text(
            text = it,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(vertical = 4.dp),
        )
    }
}

@Composable
private fun MyListsSource(
    api: TornApi,
    onImport: (List<ChainPlayer>) -> Unit,
) {
    var targetRows by remember { mutableStateOf<List<PickablePlayer>>(emptyList()) }
    var enemyRows by remember { mutableStateOf<List<PickablePlayer>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf(ChainOrigin.TARGET) }

    LaunchedEffect(Unit) {
        try {
            val targets = api.getUserList("Targets")
            targetRows = targets.mapNotNull { row ->
                val player = ChainMapper.fromListRow(row, ChainOrigin.TARGET, 0)
                val pid = player.playerId ?: return@mapNotNull null
                PickablePlayer(playerId = pid, name = player.name, subtitle = listSubtitle(player), player = player)
            }
            val enemies = api.getUserList("Enemies")
            enemyRows = enemies.mapNotNull { row ->
                val player = ChainMapper.fromListRow(row, ChainOrigin.ENEMY, 0)
                val pid = player.playerId ?: return@mapNotNull null
                PickablePlayer(playerId = pid, name = player.name, subtitle = listSubtitle(player), player = player)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = ErrorMessages.forRefresh(e)
        } finally {
            loading = false
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = tab == ChainOrigin.TARGET,
            onClick = { tab = ChainOrigin.TARGET },
            label = { Text("Targets (${targetRows.size})") },
        )
        FilterChip(
            selected = tab == ChainOrigin.ENEMY,
            onClick = { tab = ChainOrigin.ENEMY },
            label = { Text("Enemies (${enemyRows.size})") },
        )
    }
    Spacer(Modifier.size(8.dp))
    ErrorText(error)
    PlayerPicker(
        rows = if (tab == ChainOrigin.TARGET) targetRows else enemyRows,
        loading = loading,
        importLabel = "Import",
        onImport = onImport,
        selectionKey = tab,
    )
}

private fun listSubtitle(player: ChainPlayer): String = buildString {
    player.level?.let { append("Lv $it") }
    player.state?.let { state ->
        if (isNotEmpty()) append(" · ")
        append(state)
    }
}

@Composable
private fun FactionSource(
    api: TornApi,
    onImport: (List<ChainPlayer>) -> Unit,
    enemyFactionId: Long? = null,
    enemyFactionName: String? = null,
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var memberRows by remember { mutableStateOf<List<PickablePlayer>>(emptyList()) }
    var factionMatches by remember { mutableStateOf<List<Pair<Long, String>>>(emptyList()) }
    var loadedFactionId by remember { mutableStateOf<Long?>(null) }

    fun loadMembers(factionId: Long) {
        loading = true
        error = null
        scope.launch {
            try {
                val members = api.getFactionMembers(factionId)
                memberRows = members.mapNotNull { row ->
                    val player = ChainMapper.fromMemberRow(row, factionId, 0)
                    val pid = player.playerId ?: return@mapNotNull null
                    PickablePlayer(playerId = pid, name = player.name, subtitle = listSubtitle(player), player = player)
                }
                factionMatches = emptyList()
                loadedFactionId = factionId
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = ErrorMessages.forRefresh(e)
                memberRows = emptyList()
                loadedFactionId = null
            } finally {
                loading = false
            }
        }
    }

    // Default to the enemy faction's roster while at war (auto-load once
    // per enemy id); manual loads afterwards behave as before.
    LaunchedEffect(enemyFactionId) {
        val id = enemyFactionId
        if (id != null && id > 0L) {
            query = id.toString()
            loadMembers(id)
        }
    }

    fun onLoadClicked() {
        val q = query.trim()
        val numericId = q.toLongOrNull()
        if (numericId != null) {
            loadMembers(numericId)
            return
        }
        if (q.isBlank()) return
        loading = true
        error = null
        loadedFactionId = null
        scope.launch {
            try {
                factionMatches = api.getFactionSearch(q).mapNotNull { f ->
                    val id = f.id ?: return@mapNotNull null
                    id to (f.name.orEmpty() + f.tag?.let { " [$it]" }.orEmpty())
                }
                memberRows = emptyList()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = ErrorMessages.forRefresh(e)
                factionMatches = emptyList()
            } finally {
                loading = false
            }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Faction id or name") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.size(8.dp))
        OutlinedButton(onClick = { onLoadClicked() }, enabled = query.isNotBlank() && !loading) {
            Text("Load")
        }
    }
    ErrorText(error)

    if (factionMatches.isNotEmpty()) {
        Text(
            text = "Pick a faction:",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        factionMatches.forEach { (id, label) ->
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { loadMembers(id) }
                    .padding(vertical = 10.dp),
            )
        }
    } else {
        Spacer(Modifier.size(8.dp))
        if (enemyFactionId != null && loadedFactionId == enemyFactionId) {
            val enemyLabel = enemyFactionName?.takeIf { it.isNotBlank() } ?: "#$enemyFactionId"
            Text(
                text = "Current war enemy: $enemyLabel — roster auto-loaded.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        PlayerPicker(
            rows = memberRows,
            loading = loading,
            importLabel = "Import members",
            onImport = onImport,
        )
    }
}

@Composable
private fun ByIdSource(
    api: TornApi,
    onImport: (List<ChainPlayer>) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun add() {
        val id = parsePlayerIdInput(text)
        if (id == null) {
            error = "Couldn't find a player id in that — paste an id or a profile URL."
            return
        }
        loading = true
        error = null
        scope.launch {
            try {
                val profile = api.getUserBasic(id)
                if (profile == null) {
                    error = "No player found with id $id."
                } else {
                    onImport(listOf(ChainMapper.fromBasic(profile, 0)))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = ErrorMessages.forRefresh(e)
            } finally {
                loading = false
            }
        }
    }

    Column {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Player id or profile URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.size(4.dp))
        Text(
            text = "Accepts an id, or a copied profiles.php?XID=… / loader.php?user2ID=… link.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ErrorText(error)
        Spacer(Modifier.size(12.dp))
        Button(
            onClick = { add() },
            enabled = text.isNotBlank() && !loading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
            }
            Text("Add player")
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** Parse a bare id, `profiles.php?XID=123`, or `loader.php?user2ID=123` link. */
internal fun parsePlayerIdInput(input: String): Long? {
    val trimmed = input.trim()
    trimmed.toLongOrNull()?.let { if (it > 0) return it }
    val regex = Regex("""(?:XID|user2ID)=(\d+)""")
    return regex.find(trimmed)?.groupValues?.get(1)?.toLongOrNull()?.takeIf { it > 0 }
}

/** Torn caps `user/search` at 20 searches/minute per player (plan §2.4). */
private const val SEARCH_COOLDOWN_MS = 3_000L

/** Extract the opaque `cursor` paging token from a `_metadata.links.next` URL. */
internal fun parseSearchCursor(nextUrl: String?): String? {
    if (nextUrl.isNullOrBlank()) return null
    val query = nextUrl.substringAfter('?', "")
    return query.split('&')
        .firstOrNull { it.startsWith("cursor=") }
        ?.substringAfter('=')
        ?.takeIf { it.isNotBlank() }
}

/**
 * Random page offsets for the shuffle action (the search API has no random
 * parameter): [pageCount] distinct offsets in `[0, total - pageSize]`, or
 * just the first page when everything fits in one page.
 */
internal fun randomOffsets(
    total: Long,
    pageCount: Int,
    pageSize: Long = 25L,
    random: Random = Random.Default,
): List<Long> {
    if (total <= pageSize) return listOf(0L)
    val maxOffset = total - pageSize
    return List(pageCount) { random.nextLong(0L, maxOffset + 1) }.distinct()
}

/** The shuffle sample: distinct players, randomly ordered, capped at [limit]. */
internal fun sampleSearchResults(
    rows: List<UserSearchRowDto>,
    limit: Int = 20,
    random: Random = Random.Default,
): List<UserSearchRowDto> = rows.distinctBy { it.id }.shuffled(random).take(limit)

/**
 * Advanced player search (plan §5.8): mirrors Torn's filter grammar through
 * the pure [SearchFilters] builder. Results carry no status — importing
 * enriches each selected player with one `user/<id>/basic` call. The last
 * filter set is persisted and restored on open; searches are throttled to
 * Torn's 20/min cap with a visible countdown.
 */
@Composable
private fun AdvancedSearchSource(
    api: TornApi,
    initialJson: String,
    onPersistFilters: (String) -> Unit,
    onImport: (List<ChainPlayer>) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val restored = remember(initialJson) { SearchFilters.decodeQuery(initialJson) }
    fun restoredDynamic(field: SearchFilters.DynamicField, op: SearchFilters.DynamicOp): String =
        restored?.dynamic?.firstOrNull { it.field == field && it.op == op }?.value?.toString().orEmpty()

    var name by remember { mutableStateOf(restored?.name.orEmpty()) }
    var relationship by remember { mutableStateOf(restored?.relationship) }
    var lastAction by remember { mutableStateOf(restored?.lastAction) }
    var gender by remember { mutableStateOf(restored?.gender) }
    var levelMin by remember { mutableStateOf(restoredDynamic(SearchFilters.DynamicField.LEVEL, SearchFilters.DynamicOp.GE)) }
    var levelMax by remember { mutableStateOf(restoredDynamic(SearchFilters.DynamicField.LEVEL, SearchFilters.DynamicOp.LE)) }
    var daysMin by remember { mutableStateOf(restoredDynamic(SearchFilters.DynamicField.DAYS_OLD, SearchFilters.DynamicOp.GE)) }
    var daysMax by remember { mutableStateOf(restoredDynamic(SearchFilters.DynamicField.DAYS_OLD, SearchFilters.DynamicOp.LE)) }
    var factionIdsText by remember { mutableStateOf(restored?.factionIds?.joinToString(", ").orEmpty()) }

    var results by remember { mutableStateOf<List<UserSearchRowDto>>(emptyList()) }
    var total by remember { mutableStateOf<Long?>(null) }
    var nextCursor by remember { mutableStateOf<String?>(null) }
    var nextOffset by remember { mutableStateOf(0L) }
    var searched by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var cooldownUntil by remember { mutableStateOf(0L) }
    val nowTick = rememberClock(cooldownUntil > System.currentTimeMillis())
    val coolingDown = nowTick < cooldownUntil
    var shuffling by remember { mutableStateOf(false) }
    var shuffled by remember { mutableStateOf(false) }
    var activeQuery by remember { mutableStateOf<SearchFilters.Query?>(null) }

    /** Returns the query to send, or null (with [error] set) when invalid. */
    fun buildBaseQuery(): SearchFilters.Query? {
        var invalid = false
        fun num(text: String): Long? {
            val t = text.trim()
            if (t.isEmpty()) return null
            val v = t.toLongOrNull()
            if (v == null || v < 0) invalid = true
            return v
        }
        val dynamic = mutableListOf<SearchFilters.Dynamic>()
        num(levelMin)?.let { dynamic += SearchFilters.Dynamic(SearchFilters.DynamicField.LEVEL, SearchFilters.DynamicOp.GE, it) }
        num(levelMax)?.let { dynamic += SearchFilters.Dynamic(SearchFilters.DynamicField.LEVEL, SearchFilters.DynamicOp.LE, it) }
        num(daysMin)?.let { dynamic += SearchFilters.Dynamic(SearchFilters.DynamicField.DAYS_OLD, SearchFilters.DynamicOp.GE, it) }
        num(daysMax)?.let { dynamic += SearchFilters.Dynamic(SearchFilters.DynamicField.DAYS_OLD, SearchFilters.DynamicOp.LE, it) }

        val factionIds = factionIdsText.split(',', ';', ' ')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { it.toLongOrNull()?.takeIf { id -> id > 0 } }
        if (factionIdsText.isNotBlank() && factionIds.isEmpty()) invalid = true

        if (invalid) {
            error = "Check the numeric filters — level, days old and faction ids must be numbers."
            return null
        }
        // factions: overrides in/notInFaction (plan §5.8): drop the pair.
        val effectiveRelationship = if (
            factionIds.isNotEmpty() &&
            (relationship == SearchFilters.Relationship.IN_FACTION ||
                relationship == SearchFilters.Relationship.NOT_IN_FACTION)
        ) {
            null
        } else {
            relationship
        }
        return SearchFilters.Query(
            name = name.trim().ifBlank { null },
            relationship = effectiveRelationship,
            lastAction = lastAction,
            gender = gender,
            dynamic = dynamic,
            factionIds = factionIds,
        )
    }

    fun runSearch(append: Boolean, query: SearchFilters.Query) {
        loading = true
        error = null
        scope.launch {
            try {
                val response = api.searchUsers(query)
                cooldownUntil = System.currentTimeMillis() + SEARCH_COOLDOWN_MS
                val rows = response.search.orEmpty()
                activeQuery = query.copy(offset = 0L, cursor = null)
                if (!append) shuffled = false
                results = if (append) {
                    (results + rows).distinctBy { it.id }
                } else {
                    rows
                }
                total = response.metadata?.total
                nextCursor = parseSearchCursor(response.metadata?.links?.next)
                nextOffset = query.offset + rows.size
                searched = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiResponseException) {
                error = "Torn search is unavailable right now — use Add by id or import from a list."
            } catch (e: Exception) {
                error = ErrorMessages.forRefresh(e)
            } finally {
                loading = false
            }
        }
    }

    fun onSearchClicked() {
        val base = buildBaseQuery() ?: return
        onPersistFilters(SearchFilters.encodeQuery(base))
        runSearch(append = false, query = base)
    }

    fun onLoadMoreClicked() {
        val base = buildBaseQuery() ?: return
        val query = if (!base.name.isNullOrBlank()) {
            base.copy(offset = nextOffset, cursor = null)
        } else {
            base.copy(cursor = nextCursor)
        }
        runSearch(append = true, query = query)
    }

    /**
     * Replace the results with 20 random matches (plan §5.8 follow-up).
     * The API has no random parameter, so: name searches fetch pages at
     * random offsets, nameless searches walk a few cursor pages — every
     * extra fetch is quota-spaced like a normal search.
     */
    fun shuffleResults() {
        val base = activeQuery ?: buildBaseQuery() ?: return
        val totalCount = total ?: return
        shuffling = true
        error = null
        scope.launch {
            try {
                val pool = results.toMutableList()
                if (!base.name.isNullOrBlank() && totalCount > 25) {
                    val offsets = randomOffsets(totalCount, pageCount = 2)
                    for ((index, offset) in offsets.withIndex()) {
                        if (index > 0) delay(SEARCH_COOLDOWN_MS + 100)
                        val response = api.searchUsers(base.copy(offset = offset, cursor = null))
                        cooldownUntil = System.currentTimeMillis() + SEARCH_COOLDOWN_MS
                        pool += response.search.orEmpty()
                    }
                } else {
                    var cursor = nextCursor
                    var pages = 0
                    while (cursor != null && pages < 3) {
                        val response = api.searchUsers(base.copy(offset = 0L, cursor = cursor))
                        cooldownUntil = System.currentTimeMillis() + SEARCH_COOLDOWN_MS
                        pool += response.search.orEmpty()
                        cursor = parseSearchCursor(response.metadata?.links?.next)
                        pages++
                        if (cursor != null && pages < 3) delay(SEARCH_COOLDOWN_MS + 100)
                    }
                }
                results = sampleSearchResults(pool, limit = 20)
                shuffled = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiResponseException) {
                error = "Torn search is unavailable right now — use Add by id or import from a list."
            } catch (e: Exception) {
                error = ErrorMessages.forRefresh(e)
            } finally {
                shuffling = false
            }
        }
    }

    /** Import enriches each selected search row with its live status (§2.4). */
    fun importSelected(players: List<ChainPlayer>) {
        scope.launch {
            importing = true
            try {
                val enriched = players.map { base ->
                    val pid = base.playerId
                    val profile = if (pid == null) {
                        null
                    } else {
                        try {
                            api.getUserBasic(pid.toLong())
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            null
                        }
                    }
                    if (profile == null) {
                        base
                    } else {
                        base.copy(
                            name = profile.name?.takeIf { it.isNotBlank() } ?: base.name,
                            level = profile.level ?: base.level,
                            state = profile.status?.state,
                            until = profile.status?.until,
                        )
                    }
                }
                onImport(enriched)
            } finally {
                importing = false
            }
        }
    }

    val pickableRows = results.mapNotNull { row ->
        val player = ChainMapper.fromSearchRow(row, 0)
        val pid = player.playerId ?: return@mapNotNull null
        PickablePlayer(
            playerId = pid,
            name = player.name,
            subtitle = searchSubtitle(row),
            player = player,
        )
    }
    val hasName = name.isNotBlank()
    val canLoadMore = searched && !loading && !coolingDown && !shuffled && !shuffling &&
        (nextCursor != null || (hasName && total != null && results.size.toLong() < total!!))
    val canShuffle = searched && !loading && !shuffling && !coolingDown && !shuffled &&
        (total ?: 0L) > 20 && results.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 640.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text(
            text = "Mirrors Torn's advanced search. Results show no status — importing fetches it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.size(8.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Name (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.size(8.dp))
        FilterDropdown(
            label = "Status",
            options = listOf(
                null to "Any",
                SearchFilters.Relationship.MARRIED to "Married",
                SearchFilters.Relationship.NOT_MARRIED to "Not married",
                SearchFilters.Relationship.TRAVELING to "Traveling",
                SearchFilters.Relationship.NOT_TRAVELING to "Not traveling",
                SearchFilters.Relationship.IN_FACTION to "In a faction",
                SearchFilters.Relationship.NOT_IN_FACTION to "Not in a faction",
                SearchFilters.Relationship.IN_COMPANY to "In a company",
                SearchFilters.Relationship.NOT_IN_COMPANY to "Not in a company",
                SearchFilters.Relationship.IN_HOSPITAL to "In hospital",
                SearchFilters.Relationship.NOT_IN_HOSPITAL to "Not in hospital",
                SearchFilters.Relationship.IN_JAIL to "In jail",
                SearchFilters.Relationship.NOT_IN_JAIL to "Not in jail",
                SearchFilters.Relationship.IN_FEDERAL_JAIL to "In federal jail",
                SearchFilters.Relationship.NOT_IN_FEDERAL_JAIL to "Not in federal jail",
            ),
            selected = relationship,
            onSelect = { relationship = it },
        )
        Spacer(Modifier.size(8.dp))
        FilterDropdown(
            label = "Last action",
            // Buckets are inactivity ranges ("at least X ago"), verified
            // against the live API: an account active minutes ago matches
            // only Recent, and lastActionYearAgo alone matches ~2.4M
            // dormant accounts.
            options = listOf(
                null to "Any",
                SearchFilters.LastAction.NOW to "Online now",
                SearchFilters.LastAction.RECENT to "Recently active",
                SearchFilters.LastAction.HOUR_AGO to "Over an hour ago",
                SearchFilters.LastAction.DAY_AGO to "Over a day ago",
                SearchFilters.LastAction.WEEK_AGO to "Over a week ago",
                SearchFilters.LastAction.MONTH_AGO to "Over a month ago",
                SearchFilters.LastAction.YEAR_AGO to "Over a year ago",
            ),
            selected = lastAction,
            onSelect = { lastAction = it },
        )
        Spacer(Modifier.size(8.dp))
        FilterDropdown(
            label = "Gender",
            options = listOf(
                null to "Any",
                SearchFilters.Gender.MALE to "Male",
                SearchFilters.Gender.FEMALE to "Female",
                SearchFilters.Gender.ENBY to "Enby",
            ),
            selected = gender,
            onSelect = { gender = it },
        )
        Spacer(Modifier.size(8.dp))
        NumericRangeRow("Level", levelMin, { levelMin = it }, levelMax, { levelMax = it })
        NumericRangeRow("Days old", daysMin, { daysMin = it }, daysMax, { daysMax = it })
        OutlinedTextField(
            value = factionIdsText,
            onValueChange = { factionIdsText = it },
            label = { Text("Faction ids (comma separated)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (factionIdsText.isNotBlank() &&
            (relationship == SearchFilters.Relationship.IN_FACTION ||
                relationship == SearchFilters.Relationship.NOT_IN_FACTION)
        ) {
            Text(
                text = "Faction ids override the in/not-in-faction status — that filter will be ignored.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Spacer(Modifier.size(12.dp))
        Button(
            onClick = { onSearchClicked() },
            enabled = !loading && !coolingDown && !importing,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Searching…")
            } else {
                Text("Search players")
            }
        }
        if (coolingDown) {
            val secs = ((cooldownUntil - nowTick + 999) / 1000).coerceAtLeast(1)
            Text(
                text = "Search quota: ready again in ${secs}s (Torn allows 20/min).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        ErrorText(error)
        if (searched || loading) {
            Spacer(Modifier.size(8.dp))
            total?.let {
                Text(
                    text = "$it matching players",
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(Modifier.size(4.dp))
            }
            PlayerPicker(
                rows = pickableRows,
                loading = loading,
                importLabel = "Import",
                onImport = { importSelected(it) },
                selectionKey = "advanced",
                importing = importing,
                emptyText = "No players match those filters.",
                footer = {
                    if (canShuffle || shuffling) {
                        OutlinedButton(
                            onClick = { shuffleResults() },
                            enabled = canShuffle,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (shuffling) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(8.dp))
                                Text("Shuffling…")
                            } else {
                                Text("Shuffle results")
                            }
                        }
                        Spacer(Modifier.size(8.dp))
                    }
                    if (canLoadMore) {
                        OutlinedButton(
                            onClick = { onLoadMoreClicked() },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Load more") }
                        Spacer(Modifier.size(8.dp))
                    }
                },
            )
        }
    }
}

private fun searchSubtitle(row: UserSearchRowDto): String {
    val parts = mutableListOf<String>()
    row.level?.let { parts += "Lv $it" }
    row.faction_id?.let { parts += "Faction #$it" }
    row.online?.takeIf { it.isNotBlank() }?.let { parts += it }
    parts += "status on add"
    return parts.joinToString(" · ")
}

@Composable
private fun NumericRangeRow(
    label: String,
    min: String,
    onMinChange: (String) -> Unit,
    max: String,
    onMaxChange: (String) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = min,
            onValueChange = onMinChange,
            label = { Text("$label min") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = max,
            onValueChange = onMaxChange,
            label = { Text("$label max") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(Modifier.size(8.dp))
}

/** A read-only dropdown field used by the advanced-search filter form. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> FilterDropdown(
    label: String,
    options: List<Pair<T?, String>>,
    selected: T?,
    onSelect: (T?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selected }?.second ?: options.first().second
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    },
                )
            }
        }
    }
}


