package com.torn.efficient.feature.chaining

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.torn.efficient.core.data.ChainWatcher
import com.torn.efficient.core.data.db.ChainTargetEntity
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.notif.ChainWatchService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChainUiState(
    val targets: List<ChainTargetEntity> = emptyList(),
    val currentPosition: Int = 0,
    val activeId: Long? = null,
    /** Faction id being watched, 0 = not watching. */
    val watchFactionId: Long = 0,
    /** The user's own faction id (0 = none / unknown), used to seed the watch. */
    val myFactionId: Long = 0,
    /** Watcher poll interval in ms. */
    val pollIntervalMs: Long = ChainWatcher.DEFAULT_INTERVAL_MS,
    /** Live chain snapshot from the API (null when not watching / never fetched). */
    val chain: ChainSnapshotUi? = null,
    /** True while the watcher is backing off from rate limits. */
    val rateLimited: Boolean = false,
)

/** UI-facing chain snapshot (plain fields, no Room dependency). */
data class ChainSnapshotUi(
    val factionId: Long,
    val chainId: Long,
    val current: Int,
    val max: Int,
    val timeoutSeconds: Long,
    val cooldown: Long,
    val fetchedAtElapsed: Long,
)

class ChainViewModel(
    private val container: ServiceContainer,
) : ViewModel() {

    private val repo = container.chainRepository()
    private val settings = container.settingsRepository()
    private val _state = MutableStateFlow(ChainUiState())
    val state: StateFlow<ChainUiState> = _state

    init {
        viewModelScope.launch {
            repo.observeTargets().collect { targets ->
                val active = targets.firstOrNull { it.active }?.id
                _state.update { it.copy(targets = targets, activeId = active) }
            }
        }
        viewModelScope.launch {
            repo.observeState().collect { st ->
                _state.update { it.copy(currentPosition = st?.currentPosition ?: 0) }
            }
        }
        viewModelScope.launch {
            container.chainWatcher.snapshot.collect { snap ->
                _state.update {
                    it.copy(
                        chain = snap?.let { s ->
                            ChainSnapshotUi(
                                factionId = s.factionId,
                                chainId = s.chainId,
                                current = s.current,
                                max = s.max,
                                timeoutSeconds = s.timeoutSeconds,
                                cooldown = s.cooldown,
                                fetchedAtElapsed = s.fetchedAtElapsed,
                            )
                        },
                    )
                }
            }
        }
        viewModelScope.launch {
            container.chainWatcher.rateLimited.collect { limited ->
                _state.update { it.copy(rateLimited = limited) }
            }
        }
        viewModelScope.launch {
            container.statusRepository().observe().collect { status ->
                _state.update { it.copy(myFactionId = status?.faction?.id ?: 0L) }
            }
        }
    }

    fun addTarget(name: String, notes: String?) {
        if (name.isBlank()) return
        viewModelScope.launch { repo.addTarget(name, notes) }
    }

    fun deleteTarget(id: Long) {
        viewModelScope.launch { repo.deleteTarget(id) }
    }

    fun setActive(id: Long) {
        viewModelScope.launch { repo.setActive(id) }
    }

    /** Advance the chain: mark current target done, move to next, bump counter. */
    fun advance() {
        viewModelScope.launch {
            val targets = _state.value.targets
            val activeId = _state.value.activeId ?: targets.firstOrNull()?.id ?: return@launch
            val index = targets.indexOfFirst { it.id == activeId }
            if (index >= 0 && index + 1 < targets.size) {
                repo.setActive(targets[index + 1].id)
            }
            repo.increment()
        }
    }

    fun reset() {
        viewModelScope.launch { repo.resetChain() }
    }

    /** Start (or restart) watching the user's own faction at [intervalMs]. */
    fun startWatch(factionId: Long, intervalMs: Long) {
        settings.chainPollIntervalMs = intervalMs
        _state.update { it.copy(pollIntervalMs = intervalMs, watchFactionId = factionId) }
        container.chainWatcher.start(factionId, intervalMs)
        ChainWatchService.start(context = container.appContext(), factionId = factionId, intervalMs = intervalMs)
    }

    /** Stop watching. */
    fun stopWatch() {
        _state.update { it.copy(watchFactionId = 0, rateLimited = false) }
        container.chainWatcher.stop()
        ChainWatchService.stop(context = container.appContext())
    }

    fun setInterval(intervalMs: Long) {
        _state.update { it.copy(pollIntervalMs = intervalMs) }
        val faction = _state.value.watchFactionId
        if (faction > 0) {
            container.chainWatcher.start(faction, intervalMs)
            ChainWatchService.start(context = container.appContext(), factionId = faction, intervalMs = intervalMs)
        }
    }
}
