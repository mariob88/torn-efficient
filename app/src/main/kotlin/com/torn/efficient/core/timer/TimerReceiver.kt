package com.torn.efficient.core.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.torn.efficient.core.notif.NotificationChannels
import com.torn.efficient.core.notif.Notifier

/**
 * Receives the exact alarm fired by [TimerService] and posts the "your
 * energy is full / you've landed / cooldown ended" notification.
 *
 * Declared in AndroidManifest.xml; the matching notification channel is
 * created at app start (NotificationChannels.ensure) — the receiver also
 * calls ensure() defensively in case the process restarted without the
 * Application.onCreate path running first.
 */
class TimerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_ID, 0)
        val label = intent.getStringExtra(EXTRA_LABEL) ?: return
        val atMs = intent.getLongExtra(EXTRA_AT, 0L)
        if (id == 0 || atMs <= 0L) return

        NotificationChannels.ensure(context)
        if (!Notifier.hasPermission(context)) return

        val channel = intent.getStringExtra(EXTRA_CHANNEL) ?: NotificationChannels.STATUS
        val targetKey = intent.getStringExtra(EXTRA_TARGET)

        val builder = Notifier.builder(
            context = context,
            channel = channel,
            id = id,
            title = label,
            text = "Tap to open torn-efficient.",
            targetKey = targetKey,
        ).setPriority(NotificationCompat.PRIORITY_HIGH)

        try {
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked between the check above and the post — ignore.
        }
    }

    companion object {
        const val EXTRA_ID = "com.torn.efficient.timer.id"
        const val EXTRA_LABEL = "com.torn.efficient.timer.label"
        const val EXTRA_AT = "com.torn.efficient.timer.at"
        const val EXTRA_CHANNEL = "com.torn.efficient.timer.channel"
        const val EXTRA_TARGET = "com.torn.efficient.timer.target"
    }
}
