package com.torn.efficient.core.notif

import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.torn.efficient.core.model.AlertDirection
import com.torn.efficient.core.model.StockAlertEvent
import com.torn.efficient.ui.AppTarget
import java.util.Locale

/**
 * Posts local price-alert notifications.
 *
 * There is no push API for Torn prices, so alerts are evaluated on foreground
 * market refreshes and by the existing 15-minute WorkManager job. Notifications
 * are SEC-08 lock-screen-safe (generic public version is supplied by
 * [Notifier.builder]); the stable id derives from the alert id so re-posting
 * replaces rather than stacks.
 */
object StockAlertNotifier {

    private const val BASE_ID = 6000

    /** Stable notification id for an alert, within the app's alert id range. */
    fun notificationId(alertId: Long): Int = BASE_ID + (alertId and 0xFFFFL).toInt()

    fun post(context: Context, events: List<StockAlertEvent>) {
        events.forEach { post(context, it) }
    }

    fun post(context: Context, event: StockAlertEvent) {
        if (!Notifier.hasPermission(context)) return
        val alert = event.alert
        val stock = event.stock
        val id = notificationId(alert.id)
        val title = "${stock.acronym} price alert"
        val direction = when (alert.direction) {
            AlertDirection.ABOVE -> "rises above"
            AlertDirection.BELOW -> "falls below"
        }
        val text = "${stock.name} is now ${price(event.price)} — alert $direction ${price(alert.threshold)}"
        val builder = Notifier.builder(
            context = context,
            channel = NotificationChannels.STOCK_ALERTS,
            id = id,
            title = title,
            text = text,
            appTargetKey = AppTarget.StockDetail(stock.id).key,
        ).setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        try {
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked between the check above and the post — ignore.
        }
    }

    private fun price(value: Double): String =
        "$" + String.format(Locale.US, "%,.2f", value)
}
