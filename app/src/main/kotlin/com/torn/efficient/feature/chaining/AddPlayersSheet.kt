package com.torn.efficient.feature.chaining

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.torn.efficient.core.api.ErrorMessages
import com.torn.efficient.core.api.TornApi
import com.torn.efficient.core.data.ChainMapper
import com.torn.efficient.core.data.db.ChainOrigin
import com.torn.efficient.core.model.ChainPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class AddSource(val label: String) {
    MY_LISTS("My lists"),
    FACTION("Faction"),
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
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        AddPlayersContent(api = api, onImport = onImport)
    }
}

@Composable
private fun AddPlayersContent(
    api: TornApi,
    onImport: (List<ChainPlayer>) -> Unit,
) {
    var source by remember { mutableStateOf(AddSource.MY_LISTS) }

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = "Add players",
            style = MaterialTheme.typography.titleLarge,
        )
        Spacer(Modifier.size(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            AddSource.FACTION -> FactionSource(api = api, onImport = onImport)
            AddSource.BY_ID -> ByIdSource(api = api, onImport = onImport)
        }
        Spacer(Modifier.size(16.dp))
    }
}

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
) {
    var selected by remember(rows) { mutableStateOf<Set<Int>>(emptySet()) }
    if (loading) {
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    if (rows.isEmpty()) {
        Text(
            text = "Nothing to pick here yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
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
    Spacer(Modifier.size(12.dp))
    Button(
        onClick = {
            onImport(rows.filter { it.playerId in selected }.map { it.player })
        },
        enabled = selected.isNotEmpty(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (selected.isEmpty()) importLabel else "$importLabel (${selected.size})")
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
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var memberRows by remember { mutableStateOf<List<PickablePlayer>>(emptyList()) }
    var factionMatches by remember { mutableStateOf<List<Pair<Long, String>>>(emptyList()) }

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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = ErrorMessages.forRefresh(e)
                memberRows = emptyList()
            } finally {
                loading = false
            }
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


