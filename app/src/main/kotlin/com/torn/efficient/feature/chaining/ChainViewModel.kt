package com.torn.efficient.feature.chaining

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.torn.efficient.core.data.db.ChainTargetEntity
import com.torn.efficient.core.di.ServiceContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChainUiState(
    val targets: List<ChainTargetEntity> = emptyList(),
    val currentPosition: Int = 0,
    val activeId: Long? = null,
)

class ChainViewModel(
    private val container: ServiceContainer,
) : ViewModel() {

    private val repo = container.chainRepository()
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
}