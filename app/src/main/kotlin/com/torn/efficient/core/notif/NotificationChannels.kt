package com.torn.efficient.core.notif

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

/**
 * Notification channels (created once at app start).
 *
 * Channel colors match the app palette: energy amber for status alerts,
 * Torn crimson for travel — so the two are distinguishable at a glance.
 */
object NotificationChannels {
    const val STATUS = "status"
    const val TRAVEL = "travel"
    const val CHAIN_ALERTS = "chain_alerts_v1"
    const val CHAIN_WATCH = "chain_watch"
    const val STOCK_ALERTS = "stock_alerts"

    const val STATUS_COLOR = 0xFFE0A100.toInt()
    const val TRAVEL_COLOR = 0xFFB00020.toInt()
    const val CHAIN_ALERTS_COLOR = 0xFF7B1FA2.toInt()
    const val CHAIN_WATCH_COLOR = 0xFF00695C.toInt()
    const val STOCK_ALERTS_COLOR = 0xFF2E7D32.toInt()

    fun ensure(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                STATUS,
                "Status",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Energy/nerve full and other status alerts"
                setLightColor(STATUS_COLOR)
                // SEC-08: per-notification visibility is private too; keep the
                // channel default aligned so new alerts cannot leak by default.
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                TRAVEL,
                "Travel",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Travel arrival alerts"
                setLightColor(TRAVEL_COLOR)
                // SEC-08: align with STATUS channel so arrival alerts cannot leak
                // on non-secure lock screens.
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHAIN_ALERTS,
                "Chain alerts",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Faction chain threshold alerts (1:30 / 1:00 / 0:30 remaining, chain ended)"
                setLightColor(CHAIN_ALERTS_COLOR)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHAIN_WATCH,
                "Chain watch",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Ongoing chain watcher service notification"
                setShowBadge(false)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                STOCK_ALERTS,
                "Stock alerts",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Local stock price-target alerts"
                setLightColor(STOCK_ALERTS_COLOR)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            },
        )
    }

    fun colorFor(channel: String): Int = when (channel) {
        TRAVEL -> TRAVEL_COLOR
        CHAIN_ALERTS -> CHAIN_ALERTS_COLOR
        CHAIN_WATCH -> CHAIN_WATCH_COLOR
        STOCK_ALERTS -> STOCK_ALERTS_COLOR
        else -> STATUS_COLOR
    }
}
