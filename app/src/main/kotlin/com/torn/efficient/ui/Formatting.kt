package com.torn.efficient.ui

import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Local formatting helpers (no network, no state). */
object Formatting {

    fun money(value: Long): String =
        NumberFormat.getIntegerInstance().format(value) + " TC"

    fun number(value: Int): String = NumberFormat.getIntegerInstance().format(value)

    fun number(value: Long): String = NumberFormat.getIntegerInstance().format(value)

    fun percent(part: Int, whole: Int): Int =
        if (whole <= 0) 0 else (part * 100).coerceIn(0, whole * 100) / whole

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
        val sdf = java.text.SimpleDateFormat("HH:mm", Locale.getDefault())
        return sdf.format(java.util.Date(epochSeconds * 1000L))
    }
}