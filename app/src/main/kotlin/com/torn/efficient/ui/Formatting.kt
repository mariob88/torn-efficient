package com.torn.efficient.ui

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/** Local formatting helpers (no network, no state). */
object Formatting {

    fun money(value: Long): String =
        NumberFormat.getIntegerInstance().format(value) + " TC"

    fun number(value: Int): String = NumberFormat.getIntegerInstance().format(value)

    fun number(value: Long): String = NumberFormat.getIntegerInstance().format(value)

    fun percent(part: Int, whole: Int): Int =
        if (whole <= 0) 0 else (part * 100).coerceIn(0, whole * 100) / whole

    /**
     * Compact battle-stats count for the FF badge (ADR-009): 999 → "999",
     * 237_000 → "237k", 1_400_000 → "1.4M", 2_300_000_000 → "2.3B".
     * Lowercase k, uppercase M/B/T; about three significant digits with
     * trailing zeros stripped.
     */
    fun abbreviateStats(n: Long): String {
        if (n < 1_000) return n.toString()
        val units = listOf(
            1_000L to "k",
            1_000_000L to "M",
            1_000_000_000L to "B",
            1_000_000_000_000L to "T",
        )
        var idx = 0
        while (idx + 1 < units.size && n >= units[idx + 1].first) idx++
        var value = n.toDouble() / units[idx].first
        // Rounding 999.6 up to "1000" would overflow the unit; promote instead.
        if (value >= 999.5 && idx + 1 < units.size) {
            idx++
            value = n.toDouble() / units[idx].first
        }
        val decimals = when {
            value >= 100 -> 0
            value >= 10 -> 1
            else -> 2
        }
        val text = String.format(Locale.US, "%.${decimals}f", value)
            .trimSuffixZeros()
        return text + units[idx].second
    }

    /** "1.40" → "1.4", "1.00" → "1"; integers are left untouched. */
    private fun String.trimSuffixZeros(): String =
        if (contains('.')) trimEnd('0').trimEnd('.') else this

    fun nowMs(): Long = System.currentTimeMillis()

    /**
     * Human countdown from [epochSeconds] (game time) to [nowMs].
     * Returns null if there is nothing to show (already past / unknown).
     */
    fun countdownFrom(epochSeconds: Long?, nowMs: Long): String? {
        val target = epochSeconds ?: return null
        val diffMs = target * 1000L - nowMs
        if (diffMs < 0) return null
        return duration(diffMs / 1000L)
    }

    /**
     * Compact duration for a span of seconds: "13d 5h", "3h 32m", "2m 5s", "45s".
     * Two units at most — enough for a countdown, short enough for a bar label.
     */
    fun duration(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        val d = s / 86_400
        val h = (s % 86_400) / 3_600
        val m = (s % 3_600) / 60
        val sec = s % 60
        return when {
            d > 0 -> "${d}d ${h}h"
            h > 0 -> "${h}h ${m}m"
            m > 0 -> "${m}m ${sec}s"
            else -> "${sec}s"
        }
    }

    /** Relative "x ago" for event timestamps. */
    fun relative(epochSeconds: Long, nowMs: Long): String {
        val diff = nowMs - epochSeconds * 1000L
        if (diff < 0) return "soon"
        val s = TimeUnit.MILLISECONDS.toSeconds(diff)
        return when {
            s < 60 -> "${s}s ago"
            s < 3600 -> "${s / 60}m ago"
            s < 86400 -> "${s / 3600}h ago"
            else -> "${s / 86400}d ago"
        }
    }

    /** Clock time for a timestamp (local device zone). */
    fun clock(epochSeconds: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        return sdf.format(Date(epochSeconds * 1000L))
    }

    /**
     * Date and time for a timestamp (local device zone), never a bare hour:
     * "Today 03:44", "Tomorrow 03:44", "Yesterday 21:10", "4 Dec 03:44",
     * with the year added when it differs from [nowMs]'s year.
     */
    fun dateTime(epochSeconds: Long, nowMs: Long): String {
        val zone = TimeZone.getDefault()
        val target = Calendar.getInstance(zone).apply { timeInMillis = epochSeconds * 1000L }
        val now = Calendar.getInstance(zone).apply { timeInMillis = nowMs }
        val time = clock(epochSeconds)
        val day = when {
            sameDay(target, now) -> "Today"
            sameDay(target, dayFrom(now, 1)) -> "Tomorrow"
            sameDay(target, dayFrom(now, -1)) -> "Yesterday"
            else -> null
        }
        if (day != null) return "$day $time"
        val pattern =
            if (target.get(Calendar.YEAR) == now.get(Calendar.YEAR)) "d MMM HH:mm"
            else "d MMM yyyy HH:mm"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(target.time)
    }

    /** Local midnight (epoch seconds) of [epochSeconds]; used to group events by calendar day. */
    fun dayStart(epochSeconds: Long): Long =
        Calendar.getInstance().apply {
            timeInMillis = epochSeconds * 1000L
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis / 1000L

    /** "Today", "Yesterday", "Monday, 1 Dec" or "1 Dec 2025" for an event day header. */
    fun dayLabel(epochSeconds: Long, nowMs: Long): String {
        val zone = TimeZone.getDefault()
        val target = Calendar.getInstance(zone).apply { timeInMillis = epochSeconds * 1000L }
        val now = Calendar.getInstance(zone).apply { timeInMillis = nowMs }
        return when {
            sameDay(target, now) -> "Today"
            sameDay(target, dayFrom(now, -1)) -> "Yesterday"
            target.get(Calendar.YEAR) == now.get(Calendar.YEAR) ->
                SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(target.time)
            else -> SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(target.time)
        }
    }

    private fun dayFrom(now: Calendar, offset: Int): Calendar =
        (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }

    private fun sameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.ERA) == b.get(Calendar.ERA) &&
            a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}