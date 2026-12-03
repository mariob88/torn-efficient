package com.torn.efficient.feature.events

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.torn.efficient.core.api.ApiException
import com.torn.efficient.core.api.DailyLimitException
import com.torn.efficient.core.api.InvalidKeyException
import com.torn.efficient.core.api.NetworkException
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.TornEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EventsUiState(
    val events: List<TornEvent> = emptyList(),
    val refreshing: Boolean = false,
    val loading: Boolean = true,
    val error: String? = null,
)

class EventsViewModel(
    private val container: ServiceContainer,
) : ViewModel() {

    private val repo = container.eventsRepository()
    private val _state = MutableStateFlow(EventsUiState())
    val state: StateFlow<EventsUiState> = _state

    private var started = false

    init {
        startObservation()
    }

    /**
     * Called by the screen on every entry. Screen-open refresh is explicitly
     * allowed by the performance rules. Also fixes late sign-in: a ViewModel
     * created before a key existed starts observing and refreshing here.
     */
    fun onScreenOpened() {
        if (!container.settingsRepository().hasKey) return
        startObservation()
        refresh()
    }

    private fun startObservation() {
        if (started || !container.settingsRepository().hasKey) return
        started = true
        viewModelScope.launch {
            repo.observe().collect { events ->
                _state.update { cur ->
                    // Room emits the cached list immediately (possibly empty);
                    // only a non-empty emission ends the skeleton phase.
                    cur.copy(events = events, loading = if (events.isEmpty()) cur.loading else false)
                }
            }
        }
    }

    fun refresh() {
        if (!container.settingsRepository().hasKey) return
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true, error = null) }
        viewModelScope.launch {
            try {
                repo.refresh().getOrThrow()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(refreshing = false, loading = false, error = describe(e)) }
                return@launch
            }
            _state.update { it.copy(refreshing = false, loading = false) }
        }
    }

    private fun describe(e: Throwable): String =
        when (e) {
            is InvalidKeyException -> "API key invalid or expired — check the Account tab."
            is NetworkException -> "Couldn't reach Torn. Showing cached events."
            is DailyLimitException -> "Torn daily read limit reached. Try again later."
            is ApiException -> e.message ?: "API error"
            else -> e.message ?: "Refresh failed"
        }
}
