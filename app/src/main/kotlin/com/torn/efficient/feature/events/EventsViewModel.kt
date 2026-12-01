package com.torn.efficient.feature.events

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.TornEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EventsUiState(
    val events: List<TornEvent> = emptyList(),
    val refreshing: Boolean = false,
    val error: String? = null,
)

class EventsViewModel(
    private val container: ServiceContainer,
) : ViewModel() {

    private val repo = container.eventsRepository()
    private val _state = MutableStateFlow(EventsUiState())
    val state: StateFlow<EventsUiState> = _state

    init {
        if (container.settingsRepository().hasKey) {
            viewModelScope.launch {
                repo.observe().collect { events ->
                    _state.update { cur -> cur.copy(events = events) }
                }
            }
            refresh()
        }
    }

    fun refresh() {
        if (!container.settingsRepository().hasKey) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            repo.refresh().fold(
                onSuccess = { _state.update { it.copy(refreshing = false, error = null) } },
                onFailure = { e ->
                    _state.update {
                        it.copy(refreshing = false, error = e.message ?: "Refresh failed")
                    }
                },
            )
        }
    }
}