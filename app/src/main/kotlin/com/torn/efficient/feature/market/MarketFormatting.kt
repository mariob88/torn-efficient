package com.torn.efficient.feature.market

import com.torn.efficient.core.model.StockRange
import com.torn.efficient.ui.Formatting
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Pure, testable formatting for the stock-market UI (US Torn dollar style). */
object MarketFormatting {

    private val twoDecimals: NumberFormat = NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
        isGroupingUsed = true
    }

    private fun safe(value: Double): Double = if (value.isFinite()) value else 0.0

    /** "$1,157.48" */
    fun price(value: Double): String = "$" + twoDecimals.format(safe(value))

    /** "+$4.20", "-$4.20", "$0.00" */
    fun signedPrice(value: Double): String {
        val v = safe(value)
        val sign = when {
            v > 0.0 -> "+"
            v < 0.0 -> "-"
            else -> ""
        }
        return sign + "$" + twoDecimals.format(abs(v))
    }

    /** "+1.23%", "-0.42%", "0.00%" */
    fun signedPercent(value: Double): String {
        val v = safe(value)
        val sign = when {
            v > 0.0 -> "+"
            v < 0.0 -> "-"
            else -> ""
        }
        return sign + String.format(Locale.US, "%.2f%%", abs(v))
    }

    /** Compact large dollar figures for market cap, e.g. "$32.8T". */
    fun compactMoney(value: Long): String = "$" + Formatting.abbreviateStats(value.coerceAtLeast(0L))

    fun compactMoney(value: Double): String =
        compactMoney(safe(value).coerceAtLeast(0.0).toLong())

    /** Full share count with grouping: "1,000,000". */
    fun shares(value: Long): String = NumberFormat.getIntegerInstance(Locale.US).format(value.coerceAtLeast(0L))

    /** Compact count for metadata rows, e.g. "31.8k". */
    fun compactCount(value: Long): String =
        Formatting.abbreviateStats(value.coerceAtLeast(0L))

    /** The short label used by the detail range pills. */
    fun rangeLabel(range: StockRange): String = when (range) {
        StockRange.HOUR -> "1H"
        StockRange.DAY -> "1D"
        StockRange.WEEK -> "1W"
        StockRange.MONTH -> "1M"
        StockRange.YEAR -> "1Y"
        StockRange.FULL -> "ALL"
    }

    /** "Updated 2m ago", or a neutral placeholder when no snapshot exists. */
    fun updatedAgo(updatedAtMs: Long, nowMs: Long): String {
        if (updatedAtMs <= 0L) return "Not updated yet"
        return "Updated " + Formatting.relative(updatedAtMs / 1000L, nowMs)
    }

    /** Tooltip timestamp for the chart crosshair, scaled to the selected range. */
    fun chartTimestamp(epochSeconds: Long, range: StockRange): String {
        val pattern = when (range) {
            StockRange.HOUR, StockRange.DAY -> "HH:mm"
            StockRange.WEEK, StockRange.MONTH -> "d MMM"
            StockRange.YEAR, StockRange.FULL -> "d MMM yyyy"
        }
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(epochSeconds * 1000L))
    }

    /** "0.42%" magnitude helper for the range performance row. */
    fun percentMagnitude(value: Double): String =
        String.format(Locale.US, "%.2f%%", abs(safe(value)))

    /** Signed plain number: "+$4.20", "-$4.20"; kept as an alias for clarity in call sites. */
    fun signedChange(value: Double): String = signedPrice(value)
}
