package com.torn.efficient.core.notif

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

/** Notification channels (created once at app start). */
object NotificationChannels {
    const val STATUS = "status"
    const val TRAVEL = "travel"

    fun ensure(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                STATUS,
                "Status",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "Energy/nerve full and other status alerts" },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                TRAVEL,
                "Travel",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = "Travel arrival alerts" },
        )
    }
}