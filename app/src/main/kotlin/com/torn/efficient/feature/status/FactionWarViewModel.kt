package com.torn.efficient.feature.status

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.torn.efficient.core.api.ApiException
import com.torn.efficient.core.api.DailyLimitException
import com.torn.efficient.core.api.ErrorMessages
import com.torn.efficient.core.api.InvalidKeyException
import com.torn.efficient.core.api.NetworkException
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.PlayerEstimate
import com.torn.efficient.core.model.PlayerScout
import com.torn.efficient.core.model.WarDetail
import com.torn.efficient.core.model.WarInfo
import com.torn.efficient.core.model.WarMember
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Everything the floating faction-war window renders. */
data class FactionWarUiState(
    val detail: WarDetail? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val scoutMember: WarMember? = null,
    val scout: PlayerScout? = null,
    val scoutLoading: Boolean = false,
    val scoutError: String? = null,
    /**
     * Best-effort third-party battle-stat estimates (ADR-009), keyed by player
     * id. Empty unless the user opted in; a missing entry means the UI renders
     * nothing extra. Never a source of truth for any Torn fact.
     */
    val ffEstimates: Map<Long, PlayerEstimate> = emptyMap(),
) {
    val war: WarInfo? get() = detail?.war
}

/**
 * Owns the war window's live data and its **only** timer.
 *
 * Polling exists only while a running war window is open (60 s, tightened to
 * 30 s near the target). No war / scheduled / finished wars never poll, and
 * closing the window cancels the job immediately.
 */
class FactionWarViewModel(
    container: ServiceContainer,
) : ViewModel() {

    private val repo = container.factionWarRepository()
    private val ffScouter = container.ffScouterRepository()

    private val _state = MutableStateFlow(FactionWarUiState())
    val state: StateFlow<FactionWarUiState> = _state.asStateFlow()

    private var factionId: Long? = null
    private var lastWar: WarInfo? = null
    private var pollJob: Job? = null
    private var scoutJob: Job? = null
    private var ffJob: Job? = null

    /** Member-id set the FFScouter estimates were last fetched for (ADR-009). */
    private var ffIdsFetched: Set<Long>? = null

    init {
        viewModelScope.launch {
            repo.detail.collect { detail ->
                lastWar = detail?.war
                _state.update { it.copy(detail = detail) }
                refreshFfEstimates(detail)
            }
        }
    }

    /** Called when the window opens. Fetches immediately, then polls if in a war. */
    fun open(ourFactionId: Long, war: WarInfo?) {
        if (factionId != ourFactionId) {
            factionId = ourFactionId
            lastWar = war
            ffIdsFetched = null
            _state.value = FactionWarUiState()
        } else if (war != null) {
            lastWar = war
        }
        load(manual = true)
    }

    /** Manual ⟳ or the retry rows. */
    fun refresh() = load(manual = true)

    private fun load(manual: Boolean) {
        val id = factionId ?: return
        if (_state.value.loading) return
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val war = _state.value.detail?.war ?: lastWar
            repo.refresh(id, war).fold(
                onSuccess = {
                    _state.update { it.copy(loading = false, error = null) }
                    if (manual) startPolling()
                },
                onFailure = { e ->
                    // Keep the last good detail; only surface a retry row.
                    _state.update { it.copy(loading = false, error = describe(e)) }
                },
            )
        }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive) {
                val war = _state.value.detail?.war ?: lastWar ?: return@launch
                if (war.end != null) return@launch
                val nowSeconds = System.currentTimeMillis() / 1000L
                // Scheduled wars do not poll (manual refresh only).
                if (war.start != null && war.start > nowSeconds) return@launch
                delay(pollIntervalMs(_state.value.detail))
                // Never stack requests: a manual refresh may still be in flight.
                if (!_state.value.loading) loadInternal()
            }
        }
    }

    private suspend fun loadInternal() {
        val id = factionId ?: return
        _state.update { it.copy(loading = true, error = null) }
        repo.refresh(id, _state.value.detail?.war ?: lastWar).fold(
            onSuccess = { _state.update { it.copy(loading = false, error = null) } },
            onFailure = { e -> _state.update { it.copy(loading = false, error = describe(e)) } },
        )
    }

    /** 30 s in the last stretch (near the target), 60 s otherwise (API cache floor is 29 s). */
    private fun pollIntervalMs(detail: WarDetail?): Long {
        val war = detail?.war ?: return 60_000L
        val target = war.target ?: 0L
        val nearTarget = target > 0L &&
            (war.ourScore >= target * 9L / 10L || war.theirScore >= target * 9L / 10L)
        return if (nearTarget) 30_000L else 60_000L
    }

    /** Opens the scout dialog instantly with the known member data, then enriches. */
    fun scout(member: WarMember) {
        scoutJob?.cancel()
        val cached = repo.cachedScout(member.id)
        _state.update {
            it.copy(
                scoutMember = member,
                scout = cached,
                scoutLoading = cached == null,
                scoutError = null,
            )
        }
        if (cached != null) return
        scoutJob = viewModelScope.launch {
            repo.scout(member.id).fold(
                onSuccess = { scout ->
                    _state.update {
                        it.copy(scout = scout, scoutLoading = false, scoutError = null)
                    }
                },
                onFailure = { e ->
                    _state.update { it.copy(scoutLoading = false, scoutError = describe(e)) }
                },
            )
        }
    }

    fun retryScout() {
        val member = _state.value.scoutMember ?: return
        scout(member)
    }

    fun dismissScout() {
        scoutJob?.cancel()
        scoutJob = null
        _state.update {
            it.copy(scoutMember = null, scout = null, scoutLoading = false, scoutError = null)
        }
    }

    /**
     * Best-effort third-party estimate fetch (ADR-009). Never blocks or fails
     * the war data: failures are swallowed and the last good numbers stay on
     * screen. The id-set guard means polling does not refetch; a roster change
     * does. When the feature is off the repository short-circuits to an empty
     * map, so nothing touches the network.
     */
    private fun refreshFfEstimates(detail: WarDetail?) {
        val ids = detail?.let { d ->
            buildSet {
                d.ourMembers.forEach { add(it.id) }
                d.enemyMembers.forEach { add(it.id) }
            }
        } ?: emptySet()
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

    /** Window closed: stop the poll immediately. Nothing runs in the background. */
    fun close() {
        pollJob?.cancel()
        pollJob = null
        ffJob?.cancel()
        ffJob = null
        dismissScout()
    }

    override fun onCleared() {
        close()
    }

    private fun describe(e: Throwable): String = ErrorMessages.forFactionWar(e)
}
