package com.torn.efficient.core.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import androidx.core.content.edit
import androidx.core.net.toUri
import com.torn.efficient.core.notif.NotificationChannels
import com.torn.efficient.ui.browser.GAME_TARGET_EXTRA

/**
 * One-shot phone timers for game-state deadlines: double-tapping a bar, the
 * travel card or a cooldown line creates a **system clock timer** — it shows up
 * in the Clock app and rings on its own — when the device has a clock app that
 * accepts [AlarmClock.ACTION_SET_TIMER]. Otherwise it falls back to an exact
 * [AlarmManager] alarm that posts a notification the moment the stat fills,
 * the flight lands or the cooldown ends.
 *
 * The math is pure (static, unit-tested) so the UI can derive the same
 * deadlines it renders; the scheduling side is thin and doze-friendly
 * (`setAlarmClock` fallback, docs/performance-pitfalls.md #2/#3 — no polling,
 * no background loops).
 */
class TimerService(private val context: Context) {

    /**
     * SEC-11: labels of the alarms currently armed, so a disconnect can cancel
     * them all (AlarmManager cannot enumerate its own alarms, and neither can
     * the clock app).
     */
    private val prefs = context.getSharedPreferences("torn_timers", Context.MODE_PRIVATE)

    /**
     * Schedule [label] to fire at [atEpochSeconds]. Returns a human-readable
     * summary for toast feedback, or null when nothing was scheduled
     * (deadline already in the past, or exact alarms not allowed).
     *
     * [channel] is the notification channel the alarm posts to (travel
     * arrivals use the TRAVEL channel, everything else STATUS). [targetKey],
     * when supplied, deep-links the fired notification to the matching game
     * page (plan §11); no caller supplies one yet — the §9 link inventory
     * covers only the three automatic transition alerts.
     */
    fun schedule(
        label: String,
        atEpochSeconds: Long,
        channel: String = NotificationChannels.STATUS,
        nowMs: Long = System.currentTimeMillis(),
        targetKey: String? = null,
    ): String? {
        val atMs = atEpochSeconds * 1000L
        if (atMs <= nowMs) return null
        // Preferred: a real timer in the system clock app — the only timer the
        // user can actually see (Clock → Timer), and it rings without needing
        // POST_NOTIFICATIONS. Exact alarms are irrelevant on this path.
        val seconds = timerLengthSeconds(atMs, nowMs)
        if (seconds > 0 && startClockTimer(label, seconds)) {
            prefs.edit { putStringSet(KEY_LABELS, armedLabels() + label) }
            return "Timer set: $label in ${durationText(atMs - nowMs)}"
        }
        if (!exactAlarmsAllowed()) return null
        val id = notificationId(label)
        val intent = Intent(context, TimerReceiver::class.java).apply {
            putExtra(TimerReceiver.EXTRA_ID, id)
            putExtra(TimerReceiver.EXTRA_LABEL, label)
            putExtra(TimerReceiver.EXTRA_AT, atMs)
            putExtra(TimerReceiver.EXTRA_CHANNEL, channel)
            if (targetKey != null) putExtra(TimerReceiver.EXTRA_TARGET, targetKey)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        // Fallback: setAlarmClock wakes the device at the right moment and
        // shows a system status-bar icon while armed. Needs SCHEDULE_EXACT_ALARM
        // on Android 12+ (checked above via exactAlarmsAllowed()); doze-friendly
        // — no polling, no background loops (docs/performance-pitfalls.md #2).
        alarmManager.setAlarmClock(
            AlarmManager.AlarmClockInfo(atMs, buildShowIntent(id, targetKey)),
            pending,
        )
        prefs.edit { putStringSet(KEY_LABELS, armedLabels() + label) }
        return "Timer set: $label in ${durationText(atMs - nowMs)}"
    }

    /** Cancel a previously scheduled timer (e.g. before re-scheduling). */
    fun cancel(label: String) {
        dismissClockTimer(label)
        val pending = PendingIntent.getBroadcast(
            context,
            notificationId(label),
            Intent(context, TimerReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pending != null) {
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
            pending.cancel()
        }
        prefs.edit { putStringSet(KEY_LABELS, armedLabels() - label) }
    }

    /**
     * SEC-11: cancel every alarm this app armed. Called when the API key is
     * removed so a stale "energy full / arrived / cooldown ended" alert cannot
     * fire for a player who is no longer signed in.
     */
    fun cancelAll() {
        val labels = armedLabels()
        if (labels.isEmpty()) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        labels.forEach { label ->
            dismissClockTimer(label)
            val pending = PendingIntent.getBroadcast(
                context,
                notificationId(label),
                Intent(context, TimerReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
            }
        }
        prefs.edit { remove(KEY_LABELS) }
    }

    private fun armedLabels(): Set<String> =
        prefs.getStringSet(KEY_LABELS, emptySet()).orEmpty().toSet()

    /**
     * True when the exact-alarm fallback may be used. On Android 13+ the app
     * must hold [android.Manifest.permission.SCHEDULE_EXACT_ALARM] (declared
     * in the manifest; auto-granted for apps that target it correctly, but a
     * user can revoke it — in that case the UI should send them to the settings
     * screen via [openExactAlarmSettings]).
     */
    fun exactAlarmsAllowed(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()

    /** Opens the system "Alarms & reminders" settings page (Android 13+ only). */
    fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        context.startActivity(
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                .setData("package:${context.packageName}".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /**
     * Creates a timer in the system clock app, best effort. `ACTION_SET_TIMER`
     * is documented as an activity action; some builds route it to an exported
     * service instead, so [fireClockIntent] tries both.
     */
    private fun startClockTimer(label: String, seconds: Int): Boolean =
        fireClockIntent(
            Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )

    /**
     * Best-effort dismissal of the clock timer carrying [label]. The platform
     * has no query or replace API for third-party timers, and AOSP DeskClock
     * only dismisses timers that already expired when no timer URI is passed,
     * so a running timer usually stays there.
     */
    private fun dismissClockTimer(label: String) {
        // ACTION_DISMISS_TIMER was added in API 28; on older releases there is
        // no clock-app dismiss action to send.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        fireClockIntent(
            Intent(AlarmClock.ACTION_DISMISS_TIMER).apply {
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }

    /**
     * Delivers a clock-app intent the way that app declares it (activity or
     * service). Package visibility comes from the `<queries>` entry in the
     * manifest, so resolving works on API 30+.
     */
    private fun fireClockIntent(intent: Intent): Boolean {
        val packageManager = context.packageManager
        return when {
            packageManager.resolveActivity(intent, 0) != null ->
                runCatching { context.startActivity(intent) }.isSuccess
            packageManager.resolveService(intent, 0) != null ->
                runCatching { context.startService(intent) }.isSuccess
            else -> false
        }
    }

    private fun buildShowIntent(id: Int, targetKey: String? = null): PendingIntent {
        val openApp = Intent(context, com.torn.efficient.MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (targetKey != null) putExtra(GAME_TARGET_EXTRA, targetKey)
        }
        return PendingIntent.getActivity(
            context,
            id,
            openApp,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        /**
         * Stable notification id per timer kind. Distinct from
         * NotificationScheduler's ranges (1001/1002 status, 2001 travel) so a
         * user-scheduled timer and the automatic transition alert never fight
         * for the same slot.
         */
        fun notificationId(label: String): Int = ID_BASE + (label.hashCode() and 0xFFFF)

        /** Epoch seconds when [value] of [max] fills, anchored to the snapshot. */
        fun fillAt(lastUpdatedMs: Long, value: Int, max: Int, secondsPerPoint: Int): Long? {
            if (max <= 0 || value >= max || secondsPerPoint <= 0) return null
            val missing = (max - value).toLong()
            return lastUpdatedMs / 1000L + missing * secondsPerPoint
        }

        /**
         * Bar value projected from the snapshot: the API only reports the value
         * at fetch time, but regen is deterministic (`secondsPerPoint`).
         */
        fun projected(value: Int, max: Int, secondsPerPoint: Int, elapsedSeconds: Long): Int {
            if (max <= 0 || value >= max || secondsPerPoint <= 0) return value
            val gained = elapsedSeconds / secondsPerPoint
            return (value + gained).coerceAtMost(max.toLong()).toInt()
        }

        /**
         * Chunked regen projection (energy): Torn adds [chunk] points at once
         * every [chunkSeconds], so the projected value jumps in steps of
         * [chunk] at chunk boundaries — never point by point.
         */
        fun projectedChunks(
            value: Int,
            max: Int,
            chunk: Int,
            chunkSeconds: Int,
            elapsedSeconds: Long,
        ): Int {
            if (max <= 0 || value >= max || chunk <= 0 || chunkSeconds <= 0) return value
            val gainedChunks = elapsedSeconds / chunkSeconds
            return (value + gainedChunks.toLong() * chunk).coerceAtMost(max.toLong()).toInt()
        }

        /**
         * Epoch seconds when a chunked bar fills: [chunk] points land every
         * [chunkSeconds], so the bar fills in whole chunks
         * (`ceil(missing / chunk)` of them), anchored to the snapshot.
         */
        fun fillAtChunks(
            lastUpdatedMs: Long,
            value: Int,
            max: Int,
            chunk: Int,
            chunkSeconds: Int,
        ): Long? {
            if (max <= 0 || value >= max || chunk <= 0 || chunkSeconds <= 0) return null
            val missing = max - value
            val chunks = (missing + chunk - 1) / chunk
            return lastUpdatedMs / 1000L + chunks.toLong() * chunkSeconds
        }

        /**
         * Whole seconds between [nowMs] and [atMs], clamped to a non-negative
         * [Int] — the shape [AlarmClock.EXTRA_LENGTH] expects.
         */
        fun timerLengthSeconds(atMs: Long, nowMs: Long): Int =
            ((atMs - nowMs) / 1000L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

        const val STATUS_CHANNEL = NotificationChannels.STATUS
        const val TRAVEL_CHANNEL = NotificationChannels.TRAVEL

        private const val ID_BASE = 3000
        private const val KEY_LABELS = "armed_labels"
    }
}

/** Tiny local duration formatter ("1h 5m") for toast text — no Android deps. */
private fun durationText(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m"
        else -> "${s}s"
    }
}
