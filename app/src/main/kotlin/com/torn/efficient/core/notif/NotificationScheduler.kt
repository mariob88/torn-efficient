package com.torn.efficient.core.notif

import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.ui.browser.GameTarget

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
        prefs.edit { clear() }
        manager.cancelAll()
    }

    private fun maybeEnergyFull(s: UserStatus) {
        val full = s.energy >= s.maxEnergy && s.maxEnergy > 0
        if (full && !prefs.getBoolean(KEY_ENERGY_FULL, false)) {
            notify(
                NotificationChannels.STATUS, ID_ENERGY, "Energy full", "Your energy is full (${s.energy}/${s.maxEnergy}).",
                targetKey = GameTarget.Gym.key,
            )
        }
        prefs.edit { putBoolean(KEY_ENERGY_FULL, full) }
    }

    private fun maybeNerveFull(s: UserStatus) {
        val full = s.nerve >= s.maxNerve && s.maxNerve > 0
        if (full && !prefs.getBoolean(KEY_NERVE_FULL, false)) {
            notify(
                NotificationChannels.STATUS, ID_NERVE, "Nerve full", "Your nerve is full (${s.nerve}/${s.maxNerve}).",
                targetKey = GameTarget.Crimes.key,
            )
        }
        prefs.edit { putBoolean(KEY_NERVE_FULL, full) }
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
                targetKey = GameTarget.Travel.key,
            )
            prefs.edit { putLong(KEY_TRAVEL_LAST, arrived) }
        }
    }

    private fun notify(
        channel: String,
        id: Int,
        title: String,
        text: String,
        bigText: String? = null,
        targetKey: String? = null,
    ) {
        if (!Notifier.hasPermission(context)) return
        val builder = Notifier.builder(context, channel, id, title, text, targetKey)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        if (bigText != null) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
        }
        try {
            manager.notify(id, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked between the check above and the post — ignore.
        }
    }

    companion object {
        private const val KEY_ENERGY_FULL = "energy_full"
        private const val KEY_NERVE_FULL = "nerve_full"
        private const val KEY_TRAVEL_LAST = "travel_last"
        private const val ID_ENERGY = 1001
        private const val ID_NERVE = 1002
        private const val ID_TRAVEL = 2001
    }
}