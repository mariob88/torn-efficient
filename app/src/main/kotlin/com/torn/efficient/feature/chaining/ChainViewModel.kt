package com.torn.efficient.feature.chaining

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.torn.efficient.core.data.ChainSnapshot
import com.torn.efficient.core.data.ChainWatcher
import com.torn.efficient.core.data.RefreshScope
import com.torn.efficient.core.data.db.ChainTargetEntity
import com.torn.efficient.core.data.repo.ChainRepository
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.ChainGroup
import com.torn.efficient.core.model.ChainPlayer
import com.torn.efficient.core.model.ChainSorter
import com.torn.efficient.core.model.PlayerEstimate
import com.torn.efficient.core.model.isChainReady
import com.torn.efficient.core.notif.ChainWatchService
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** UI-facing state for the Chaining tab (plan §4). */
data class ChainUiState(
    val targets: List<ChainTargetEntity> = emptyList(),
    /** Faction id being watched, 0 = not watching. */
    val watchFactionId: Long = 0,
    /** The user's own faction id (0 = none / unknown), seeds the watch. */
    val myFactionId: Long = 0,
    /** Watcher poll interval in ms. */
    val pollIntervalMs: Long = ChainWatcher.DEFAULT_INTERVAL_MS,
    /** Live chain snapshot from the API (null when not watching / never fetched). */
    val chain: ChainSnapshot? = null,
    /** True while the watcher is backing off from rate limits. */
    val rateLimited: Boolean = false,
    /** Third-party FairFight estimates keyed by player id (ADR-009); empty when the feature is off. */
    val ffEstimates: Map<Long, PlayerEstimate> = emptyMap(),
)

class ChainViewModel(
    private val container: ServiceContainer,
) : ViewModel() {

    private val repo = container.chainRepository()
    private val settings = container.settingsRepository()
    private val watcher = container.chainWatcher
    private val ffScouter = container.ffScouterRepository()

    private var ffJob: Job? = null

    /** Player-id set the FFScouter estimates were last fetched for (ADR-009). */
    private var ffIdsFetched: Set<Long>? = null

    private val _state = MutableStateFlow(ChainUiState())
    val state: StateFlow<ChainUiState> = _state.asStateFlow()

    private val _alertMessage = MutableStateFlow<String?>(null)
    val alertMessage: StateFlow<String?> = _alertMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repo.observeTargets().collect { targets ->
                _state.update { it.copy(targets = targets) }
                refreshFfEstimates(targets)
            }
        }
        viewModelScope.launch { watcher.snapshot.collect { snap -> _state.update { it.copy(chain = snap) } } }
        viewModelScope.launch {
            watcher.rateLimited.collect { limited -> _state.update { it.copy(rateLimited = limited) } }
        }
        viewModelScope.launch {
            container.statusRepository().observe().collect { status ->
                _state.update { it.copy(myFactionId = status?.faction?.id ?: 0L) }
            }
        }
        // Return-refresh from the in-app browser (same pattern as StatusViewModel).
        viewModelScope.launch {
            container.refreshBus.events
                .filter { it == RefreshScope.CHAIN }
                .collect { refresh() }
        }
        // Restore the watched faction from a previous session (service/START_STICKY).
        viewModelScope.launch {
            val watched = repo.watchFaction()
            if (watched != null && watched != 0L) {
                _state.update { it.copy(watchFactionId = watched, pollIntervalMs = settings.chainPollIntervalMs.takeIf { it > 0 } ?: ChainWatcher.DEFAULT_INTERVAL_MS) }
            }
        }
    }

    /** Manual refresh: target statuses + immediate chain poll when watching. */
    fun refresh() {
        viewModelScope.launch {
            watcher.sweepStatuses()
            if (_state.value.watchFactionId > 0) watcher.pollOnce()
        }
    }

    fun setAlertMessage(message: String?) {
        _alertMessage.value = message
    }

    fun clearAlert() {
        _alertMessage.value = null
    }

    // ---- Target list (plan §4) ----

    /** READY targets in manual order; UNAVAILABLE soonest-to-free first. */
    fun groupedTargets(): Map<ChainGroup, List<ChainPlayer>> =
        ChainSorter.group(_state.value.targets.map(::entityToPlayer))

    fun readyTargets(): List<ChainPlayer> = groupedTargets()[ChainGroup.READY].orEmpty()

    fun unavailableTargets(): List<ChainPlayer> = groupedTargets()[ChainGroup.UNAVAILABLE].orEmpty()

    /** Name-only legacy rows with no player id to link yet. */
    fun unlinkedTargets(): List<ChainTargetEntity> =
        _state.value.targets.filter { it.playerId == null }

    private fun entityToPlayer(entity: ChainTargetEntity): ChainPlayer =
        com.torn.efficient.core.data.ChainMapper.fromEntity(entity)

    /**
     * Best-effort third-party estimate fetch (ADR-009). Never blocks or fails
     * target tracking: failures are swallowed and the last good numbers stay on
     * screen. The id-set guard means the ~15 s chain poll never refetches;
     * adding, removing or linking a target does. When the feature is off the
     * repository short-circuits to an empty map, so nothing touches the network.
     */
    private fun refreshFfEstimates(targets: List<ChainTargetEntity>) {
        val ids = targets.mapNotNull { it.playerId?.toLong() }.toSet()
        if (ids == ffIdsFetched) return
        ffIdsFetched = ids
        if (ids.isEmpty()) {
            _state.update { it.copy(ffEstimates = emptyMap()) }
            return
        }
        ffJob?.cancel()
        ffJob = viewModelScope.launch {
            val fetched = runCatching { ffScouter.estimates(ids) }.getOrNull()
            if (fetched != null) _state.update { it.copy(ffEstimates = fetched) }
        }
    }

    override fun onCleared() {
        ffJob?.cancel()
        ffJob = null
    }

    /** Drag-to-reorder within READY: persists the new positions. */
    fun reorderReady(orderedIds: List<Long>) {
        viewModelScope.launch { repo.reorder(orderedIds) }
    }

    /**
     * Import/merge players (add-players sheet): dedupe by player id, cap at
     * [ChainRepository.MAX_TARGETS], then refresh statuses in the background
     * (search imports arrive without a status block).
     */
    fun importPlayers(players: List<ChainPlayer>) {
        viewModelScope.launch {
            val result = repo.importPlayers(players)
            _alertMessage.value = buildString {
                if (result.added > 0) {
                    append(if (result.added == 1) "Imported 1 player" else "Imported ${result.added} players")
                }
                if (result.skipped > 0) {
                    if (isNotEmpty()) append(" — ")
                    append("list full (max ${ChainRepository.MAX_TARGETS}), ${result.skipped} not added")
                }
            }.ifBlank { null }
            watcher.sweepStatuses()
        }
    }

    /** Legacy "link a player": attach a Torn id to a name-only row. */
    fun attachPlayer(targetId: Long, playerId: Int) {
        viewModelScope.launch { repo.attachPlayer(targetId, playerId) }
    }

    fun deleteTarget(id: Long) {
        viewModelScope.launch { repo.deleteTarget(id) }
    }

    /** Remove every tracked player ("Delete all"). */
    fun deleteAllTargets() {
        viewModelScope.launch { repo.deleteAllTargets() }
    }

    /** Remove only the currently-unavailable players. */
    fun deleteUnavailableTargets() {
        viewModelScope.launch {
            val removed = repo.deleteUnavailableTargets()
            if (removed > 0) {
                _alertMessage.value =
                    if (removed == 1) "Removed 1 unavailable player" else "Removed $removed unavailable players"
            }
        }
    }

    // ---- Watch controls ----

    /** Start (or restart) watching [factionId] at [intervalMs]; 0 = my faction. */
    fun startWatch(factionId: Long, intervalMs: Long) {
        settings.chainPollIntervalMs = intervalMs
        _state.update { it.copy(pollIntervalMs = intervalMs) }
        val resolved = if (factionId == 0L) _state.value.myFactionId else factionId
        if (resolved <= 0L) {
            _alertMessage.value = "Could not resolve your faction id — open your profile first."
            return
        }
        watcher.start(resolved, intervalMs)
        ChainWatchService.start(context = container.appContext(), factionId = resolved, intervalMs = intervalMs)
        _state.update { it.copy(watchFactionId = resolved) }
    }

    /** Stop watching; keeps the persisted watch faction so restore works. */
    fun stopWatch() {
        _state.update { it.copy(watchFactionId = 0, rateLimited = false) }
        watcher.stop()
        ChainWatchService.stop(context = container.appContext())
    }

    /** Change the poll cadence while watching (10s/15s/30s chips). */
    fun setInterval(intervalMs: Long) {
        settings.chainPollIntervalMs = intervalMs
        _state.update { it.copy(pollIntervalMs = intervalMs) }
        val faction = _state.value.watchFactionId
        if (faction > 0) {
            watcher.start(faction, intervalMs)
            ChainWatchService.start(context = container.appContext(), factionId = faction, intervalMs = intervalMs)
        }
    }
}
