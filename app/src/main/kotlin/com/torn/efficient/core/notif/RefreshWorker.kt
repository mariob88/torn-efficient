package com.torn.efficient.core.notif

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.torn.efficient.core.di.ServiceContainer

/**
 * Background refresh driven by WorkManager (pitfall rule #3: no fixed 1s loops;
 * respect doze). Refreshes status from cache→network, then evaluates local
 * notifications. Cadence is adaptive (set when enqueuing), wide when idle.
 */
class RefreshWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = ServiceContainer.get()
        if (!container.settingsRepository().hasKey) return Result.success()

        val status = container.statusRepository().refresh().getOrNull()
        container.notificationScheduler().evaluate(status)
        val events = container.eventsRepository()
        events.refresh()
        // Keeps the Social tab's unread dot current while the process is alive.
        events.unseenCount()
        // Price alerts piggyback on this existing 15-minute job; it is a no-op
        // (no network call) when no alert is enabled.
        container.stockRepository().refreshAlertPrices()

        return Result.success()
    }
}