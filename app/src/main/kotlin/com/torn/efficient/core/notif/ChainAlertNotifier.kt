package com.torn.efficient.core.notif

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.torn.efficient.R
import com.torn.efficient.core.data.ChainAlertStateMachine
import com.torn.efficient.core.data.ChainThreshold
import com.torn.efficient.ui.browser.GameTarget

/**
 * Posts the chain watcher notifications (plan §5.5):
 *  - the ongoing `CHAIN_WATCH` service notification with a Stop action,
 *  - threshold alerts (1:30 / 1:00 / 0:30 remaining) on `CHAIN_ALERTS`,
 *  - the "chain ended" alert (completed vs dropped).
 *
 * All game-state notifications are SEC-08 lock-screen-safe: content is private
 * and paired with a generic public version via [Notifier.builder].
 */
object ChainAlertNotifier {

    private const val ONGOING_ID = 4100
    private const val STOP_REQUEST_CODE = 4101
    private const val ALERT_BASE_ID = 4200

    /** Post (or replace) the ongoing low-priority watch notification. */
    fun postOngoing(context: Context, factionId: Long, watching: Boolean) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!watching) {
            manager.cancel(ONGOING_ID)
            return
        }
        val stopIntent = PendingIntent.getService(
            context,
            STOP_REQUEST_CODE,
            Intent(context, ChainWatchService::class.java).apply {
                action = ChainWatchService.ACTION_STOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notifier.builder(
            context = context,
            channel = NotificationChannels.CHAIN_WATCH,
            id = ONGOING_ID,
            title = "Watching faction chain",
            text = "Faction $factionId — tap to open the Chain tab",
            targetKey = GameTarget.FactionChain.key,
        )
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "Stop", stopIntent)
            .build()
        manager.notify(ONGOING_ID, notification)
    }

    /**
     * Post the alerts decided by the state machine. Confirm-poll semantics
     * (§5.5) are applied by the caller (the watcher/service): this method
     * posts exactly the thresholds in [decision.fired].
     */
    fun postAlerts(context: Context, factionId: Long, decision: ChainAlertStateMachine.AlertDecision) {
        if (decision.fired.isEmpty()) return
        val manager = context.getSystemService(NotificationManager::class.java)
        decision.fired.forEach { threshold ->
            val id = ALERT_BASE_ID + threshold.ordinal
            val (title, text) = when (threshold) {
                ChainThreshold.T90 -> "Chain 1:30 remaining" to
                    "Faction $factionId chain is at 1 minute 30 seconds."
                ChainThreshold.T60 -> "Chain 1:00 remaining" to
                    "Faction $factionId chain is at 1 minute remaining."
                ChainThreshold.T30 -> "Chain 0:30 remaining" to
                    "Faction $factionId chain is at 30 seconds."
                ChainThreshold.ENDED ->
                    if (decision.chainCompleted) "Chain completed" to
                        "Faction $factionId completed their chain."
                    else "Chain dropped" to
                        "Faction $factionId chain ended before completing."
            }
            manager.notify(id, Notifier.builder(
                context = context,
                channel = NotificationChannels.CHAIN_ALERTS,
                id = id,
                title = title,
                text = text,
                targetKey = GameTarget.FactionChain.key,
            ).build())
        }
    }
}
