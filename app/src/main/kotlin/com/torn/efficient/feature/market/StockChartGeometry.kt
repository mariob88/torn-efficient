package com.torn.efficient.feature.market

import com.torn.efficient.core.model.StockHistoryPoint
import kotlin.math.abs

/**
 * Pure geometry for the Compose Canvas price chart. Kept free of Android /
 * Compose types so the edge cases (empty, single point, flat series) are
 * unit-tested without an emulator.
 */
object StockChartGeometry {

    data class Point(
        val x: Float,
        val y: Float,
        val price: Double,
        val timestamp: Long,
    )

    data class Chart(
        val points: List<Point>,
        val minPrice: Double,
        val maxPrice: Double,
        val minTimestamp: Long,
        val maxTimestamp: Long,
    )

    /**
     * Projects [history] into [width] × [height], leaving [verticalPadding]
     * pixels above and below the line. Returns null for empty input or a
     * degenerate canvas. Flat/single-point series get a safe centred line.
     */
    fun compute(
        history: List<StockHistoryPoint>,
        width: Float,
        height: Float,
        verticalPadding: Float = 0f,
    ): Chart? {
        if (history.isEmpty() || width <= 0f || height <= 0f) return null
        val valid = history
            .filter { it.price.isFinite() }
            .sortedBy { it.timestamp }
        if (valid.isEmpty()) return null

        val rawMin = valid.minOf { it.price }
        val rawMax = valid.maxOf { it.price }
        val (minPrice, maxPrice) = when {
            rawMax > rawMin -> rawMin to rawMax
            rawMax != 0.0 -> rawMax * 0.99 to rawMax * 1.01
            else -> -0.5 to 0.5
        }
        val pad = verticalPadding.coerceIn(0f, (height - 1f) / 2f).coerceAtLeast(0f)
        val usable = (height - 2f * pad).coerceAtLeast(1f)
        val minTimestamp = valid.first().timestamp
        val maxTimestamp = valid.last().timestamp
        val timeSpan = maxTimestamp - minTimestamp
        val priceSpan = maxPrice - minPrice

        val points = valid.map { point ->
            val x = if (timeSpan == 0L) {
                width / 2f
            } else {
                ((point.timestamp - minTimestamp).toDouble() / timeSpan.toDouble()).toFloat() * width
            }
            val fraction = ((maxPrice - point.price) / priceSpan).toFloat().coerceIn(0f, 1f)
            val y = pad + fraction * usable
            Point(x = x, y = y, price = point.price, timestamp = point.timestamp)
        }
        return Chart(
            points = points,
            minPrice = minPrice,
            maxPrice = maxPrice,
            minTimestamp = minTimestamp,
            maxTimestamp = maxTimestamp,
        )
    }

    /** Index of the point nearest to a touch x coordinate. */
    fun nearestIndex(chart: Chart, x: Float): Int =
        chart.points.indices.minByOrNull { abs(chart.points[it].x - x) } ?: 0

    /** 0..1 vertical position for [value] within [min]..[max]. */
    fun yFraction(value: Double, min: Double, max: Double): Float {
        if (max <= min) return 0.5f
        return ((value - min) / (max - min)).toFloat().coerceIn(0f, 1f)
    }
}
