package com.torn.efficient.core.timer

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.torn.efficient.MainActivity
import com.torn.efficient.R
import com.torn.efficient.core.notif.NotificationChannels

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
        if (!hasNotificationPermission(context)) return

        val channel = intent.getStringExtra(EXTRA_CHANNEL) ?: NotificationChannels.STATUS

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
            .setContentTitle(label)
            .setContentText("Tap to open torn-efficient.")
            .setContentIntent(openApp)
            .setShowWhen(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        try {
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked between the check above and the post — ignore.
        }
    }

    private fun hasNotificationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    companion object {
        const val EXTRA_ID = "com.torn.efficient.timer.id"
        const val EXTRA_LABEL = "com.torn.efficient.timer.label"
        const val EXTRA_AT = "com.torn.efficient.timer.at"
        const val EXTRA_CHANNEL = "com.torn.efficient.timer.channel"
    }
}
