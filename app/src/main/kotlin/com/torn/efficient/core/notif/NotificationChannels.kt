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

    const val STATUS_COLOR = 0xFFE0A100.toInt()
    const val TRAVEL_COLOR = 0xFFB00020.toInt()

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
    }

    fun colorFor(channel: String): Int =
        if (channel == TRAVEL) TRAVEL_COLOR else STATUS_COLOR
}
