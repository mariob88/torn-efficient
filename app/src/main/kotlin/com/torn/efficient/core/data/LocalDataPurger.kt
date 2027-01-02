package com.torn.efficient.core.data

/**
 * SEC-11: deletes every piece of player data the app cached locally.
 *
 * "Remove key" used to clear only the encrypted key and the plain settings
 * file, leaving the status snapshot, events, chain targets/notes, notification
 * transition flags and scheduled timers on the device. [purge] wipes all of
 * them so disconnecting (switching accounts, lending the device, or stopping
 * use) actually removes the data.
 *
 * Dependencies are function references so the orchestration is unit-testable
 * without Android; [com.torn.efficient.core.di.ServiceContainer] wires the real
 * DAOs, WorkManager, notifications and alarms.
 */
class LocalDataPurger(
    private val clearStatus: suspend () -> Unit,
    private val clearEvents: suspend () -> Unit,
    private val clearChain: suspend () -> Unit,
    /** Wipes cached stocks, portfolio, chart cache, watchlist and price alerts. */
    private val clearStocks: suspend () -> Unit = {},
    private val clearFfScouter: () -> Unit,
    private val cancelRefresh: () -> Unit,
    private val clearNotifications: () -> Unit,
    private val cancelTimers: () -> Unit,
    /** Stops the chain watcher service so it cannot keep polling (and
     * repopulating chain state) with a removed key. Runs first. */
    private val stopChainWatch: () -> Unit,
    /** Drops cached avatar images and their URL metadata (public, but still
     * a trace of the previous player). */
    private val clearAvatars: () -> Unit = {},
) {
    /**
     * Cancels background work first so a refresh in flight cannot repopulate
     * the cache while it is being cleared, then wipes every table and the
     * notification/timer state.
     */
    suspend fun purge() {
        stopChainWatch()
        cancelRefresh()
        cancelTimers()
        clearNotifications()
        clearStatus()
        clearEvents()
        clearChain()
        clearStocks()
        clearFfScouter()
        clearAvatars()
    }
}
