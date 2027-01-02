package com.torn.efficient.feature.status

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.torn.efficient.core.api.ApiException
import com.torn.efficient.core.api.DailyLimitException
import com.torn.efficient.core.api.ErrorMessages
import com.torn.efficient.core.api.InvalidKeyException
import com.torn.efficient.core.api.NetworkException
import com.torn.efficient.core.data.RefreshScope
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.Detention
import com.torn.efficient.core.model.DetentionInfo
import com.torn.efficient.core.model.DetentionKind
import com.torn.efficient.core.model.UserStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

sealed interface StatusUiState {
    data object NotSignedIn : StatusUiState
    data object Loading : StatusUiState
    data class Ready(
        val status: UserStatus?,
        val detention: DetentionInfo?,
        val refreshing: Boolean,
        val error: String?,
    ) : StatusUiState
}

class StatusViewModel(
    private val container: ServiceContainer,
) : ViewModel() {

    private val repo = container.statusRepository()

    private val _state = MutableStateFlow<StatusUiState>(StatusUiState.Loading)
    val state: StateFlow<StatusUiState> = _state

    private var started = false

    init {
        onScreenOpened()
    }

    /**
     * Called every time the Status tab is entered. Also fixes late sign-in: a ViewModel
     * created before an API key existed starts observing and refreshing here, so the tab
     * recovers without quitting the app (same pattern as EventsViewModel).
     */
    fun onScreenOpened() {
        if (started) return
        if (container.settingsRepository().hasKey) {
            started = true
            // Cache-first: render whatever is in Room immediately, refresh behind it.
            viewModelScope.launch {
                repo.observe().collect { status ->
                    _state.update { current ->
                        val cur = current as? StatusUiState.Ready
                        render(status, refreshing = cur?.refreshing ?: false, error = cur?.error)
                    }
                }
            }
            // Return-refresh from in-app browser (plan §10).
            viewModelScope.launch {
                container.refreshBus.events
                    .filter { it == RefreshScope.STATUS }
                    .collect { refresh() }
            }
            refresh()
        } else {
            _state.value = StatusUiState.NotSignedIn
        }
    }

    fun refresh() {
        if (!container.settingsRepository().hasKey) return
        _state.update { markRefreshing(it, true) }
        viewModelScope.launch {
            val fallback = repo.current()
            repo.refresh().fold(
                onSuccess = { status ->
                    container.notificationScheduler().evaluate(status)
                    _state.update { markRefreshing(it, false) }
                },
                onFailure = { e ->
                    _state.update { st ->
                        val cur = st as? StatusUiState.Ready
                        val base = cur ?: render(fallback, refreshing = false, error = null)
                        if (base is StatusUiState.Ready) base.copy(refreshing = false, error = describe(e)) else st
                    }
                },
            )
        }
    }

    private fun markRefreshing(st: StatusUiState, refreshing: Boolean): StatusUiState {
        val cur = st as? StatusUiState.Ready ?: return st
        return cur.copy(refreshing = refreshing)
    }

    private fun render(status: UserStatus?, refreshing: Boolean, error: String?): StatusUiState {
        val detention = status?.let { s ->
            val kind = Detention.classify(s.status)
            if (kind == DetentionKind.NONE) null
            else DetentionInfo(kind = kind, status = s.status ?: "", releaseAt = null)
        }
        return StatusUiState.Ready(status = status, detention = detention, refreshing = refreshing, error = error)
    }

    private fun describe(e: Throwable): String = ErrorMessages.forRefresh(e)
}