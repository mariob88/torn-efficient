package com.torn.efficient.core.notif

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.torn.efficient.MainActivity
import com.torn.efficient.R
import com.torn.efficient.ui.APP_TARGET_EXTRA
import com.torn.efficient.ui.browser.GAME_TARGET_EXTRA

/**
 * SEC-08: the shared notification builder for every alert the app posts.
 *
 * Game state (energy/nerve values, travel destination, timer labels) is marked
 * [NotificationCompat.VISIBILITY_PRIVATE] and paired with a generic public
 * version, so a non-secure lock screen shows "Torn alert — unlock to view"
 * instead of the player's details. On a secure lock screen the content stays
 * hidden. Both the private and the public notification open [MainActivity].
 */
object Notifier {

    const val PUBLIC_TITLE = "Torn alert"
    const val PUBLIC_TEXT = "Unlock to view"

    /**
     * Content intent shared by the private and public notification. When
     * [targetKey] is non-null the intent carries it as [GAME_TARGET_EXTRA],
     * so tapping the notification opens [MainActivity] on the matching game
     * page (plan §11). The request code stays the notification id, so
     * re-posting replaces the previous notification instead of stacking.
     */
    fun openApp(
        context: Context,
        id: Int,
        targetKey: String? = null,
        appTargetKey: String? = null,
    ): PendingIntent = PendingIntent.getActivity(
        context,
        id,
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (targetKey != null) putExtra(GAME_TARGET_EXTRA, targetKey)
            if (appTargetKey != null) putExtra(APP_TARGET_EXTRA, appTargetKey)
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * A lock-screen-safe notification. Callers add their priority/style and post
     * it; [id] keys the content intent and must match the `notify(id, …)` call.
     * When [targetKey] is non-null the content intent deep-links the tapped
     * notification to the matching game page (plan §11).
     */
    fun builder(
        context: Context,
        channel: String,
        id: Int,
        title: String,
        text: String,
        targetKey: String? = null,
        appTargetKey: String? = null,
    ): NotificationCompat.Builder {
        val openApp = openApp(context, id, targetKey, appTargetKey)
        val publicVersion = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_torn)
            .setContentTitle(PUBLIC_TITLE)
            .setContentText(PUBLIC_TEXT)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()

        return NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_torn)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setShowWhen(true)
            .setAutoCancel(true)
    }
}
