package com.torn.efficient.core.notif

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.torn.efficient.MainActivity
import com.torn.efficient.R
import com.torn.efficient.core.model.UserStatus

/**
 * Computes local notifications from cached status — no extra API spend
 * (docs/performance-pitfalls.md #2/#3). Fires only on a *transition* (e.g. energy
 * becomes full) so the user is not spammed on every refresh.
 */
class NotificationScheduler(private val context: Context) {

    private val prefs = context.getSharedPreferences("torn_notif", Context.MODE_PRIVATE)
    private val manager = NotificationManagerCompat.from(context)

    /** Evaluate [status] and post any newly-crossed alerts. Safe to call often. */
    fun evaluate(status: UserStatus?) {
        if (status == null) return
        maybeEnergyFull(status)
        maybeNerveFull(status)
        maybeTravelArrived(status)
    }

    /**
     * SEC-11: forget every transition flag and drop any posted game-state
     * notification when the API key is removed, so a reconnect starts clean and
     * the shade does not keep showing the previous player's energy/nerve/travel.
     */
    fun clearState() {
        prefs.edit().clear().apply()
        manager.cancelAll()
    }

    private fun maybeEnergyFull(s: UserStatus) {
        val full = s.energy >= s.maxEnergy && s.maxEnergy > 0
        if (full && !prefs.getBoolean(KEY_ENERGY_FULL, false)) {
            notify(NotificationChannels.STATUS, ID_ENERGY, "Energy full", "Your energy is full (${s.energy}/${s.maxEnergy}).")
        }
        prefs.edit().putBoolean(KEY_ENERGY_FULL, full).apply()
    }

    private fun maybeNerveFull(s: UserStatus) {
        val full = s.nerve >= s.maxNerve && s.maxNerve > 0
        if (full && !prefs.getBoolean(KEY_NERVE_FULL, false)) {
            notify(NotificationChannels.STATUS, ID_NERVE, "Nerve full", "Your nerve is full (${s.nerve}/${s.maxNerve}).")
        }
        prefs.edit().putBoolean(KEY_NERVE_FULL, full).apply()
    }

    private fun maybeTravelArrived(s: UserStatus) {
        val travel = s.travel ?: return
        val arrived = travel.arrived
        // Arrived = we have an arrival timestamp in the past and it's not the sentinel "in Torn".
        val hasArrived = arrived != null && arrived > 0 && arrived * 1000 <= System.currentTimeMillis()
        val lastNotified = prefs.getLong(KEY_TRAVEL_LAST, 0L)
        if (hasArrived && arrived != lastNotified) {
            val where = travel.destination ?: "your destination"
            notify(
                channel = NotificationChannels.TRAVEL,
                id = ID_TRAVEL,
                title = "Arrived in $where",
                text = "You have landed.",
                bigText = "You have arrived in $where. Tap to open torn-efficient.",
            )
            prefs.edit().putLong(KEY_TRAVEL_LAST, arrived).apply()
        }
    }

    private fun notify(
        channel: String,
        id: Int,
        title: String,
        text: String,
        bigText: String? = null,
    ) {
        if (!hasPermission()) return
        val openApp = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_torn)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp)
            .setShowWhen(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
        if (bigText != null) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
        }
        try {
            manager.notify(id, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked between the check above and the post — ignore.
        }
    }

    private fun hasPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    companion object {
        private const val KEY_ENERGY_FULL = "energy_full"
        private const val KEY_NERVE_FULL = "nerve_full"
        private const val KEY_TRAVEL_LAST = "travel_last"
        private const val ID_ENERGY = 1001
        private const val ID_NERVE = 1002
        private const val ID_TRAVEL = 2001
    }
}