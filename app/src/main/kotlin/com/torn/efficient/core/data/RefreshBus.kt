package com.torn.efficient.core.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * Process-scoped bus for debounced return-refresh after the in-app browser closes.
 * The [BrowserHost] emits the accumulated [RefreshScope]s; ViewModels collect and
 * call their own refresh methods. No new dependency — plain coroutines.
 */
class RefreshBus {
    private val _events = MutableSharedFlow<RefreshScope>(extraBufferCapacity = 8)
    val events: SharedFlow<RefreshScope> = _events

    fun requestAll(scopes: Set<RefreshScope>) {
        scopes.forEach { _events.tryEmit(it) }
    }
}