package com.torn.efficient.feature.market

import com.torn.efficient.core.model.StockHistoryPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class StockChartGeometryTest {

    private fun point(timestamp: Long, price: Double) = StockHistoryPoint(timestamp, price)

    @Test
    fun `empty input or zero canvas returns null`() {
        assertNull(StockChartGeometry.compute(emptyList(), 100f, 100f))
        assertNull(StockChartGeometry.compute(listOf(point(1, 1.0)), 0f, 100f))
        assertNull(StockChartGeometry.compute(listOf(point(1, 1.0)), 100f, 0f))
        assertNull(StockChartGeometry.compute(listOf(point(1, Double.NaN)), 100f, 100f))
    }

    @Test
    fun `line scales x by timestamp and y inverted by price with padding`() {
        val chart = StockChartGeometry.compute(
            history = listOf(point(200, 20.0), point(100, 10.0), point(300, 30.0)),
            width = 300f,
            height = 110f,
            verticalPadding = 10f,
        )
        assertNotNull(chart)
        chart!!
        assertEquals(listOf(100L, 200L, 300L), chart.points.map { it.timestamp })
        assertEquals(10.0, chart.minPrice, 0.0)
        assertEquals(30.0, chart.maxPrice, 0.0)
        // x spans 0..300 across timestamps 100..300.
        assertEquals(0f, chart.points[0].x, 0.001f)
        assertEquals(150f, chart.points[1].x, 0.001f)
        assertEquals(300f, chart.points[2].x, 0.001f)
        // y padded: max price at top padding (10), min at height - padding (100).
        assertEquals(100f, chart.points[0].y, 0.001f)
        assertEquals(55f, chart.points[1].y, 0.001f)
        assertEquals(10f, chart.points[2].y, 0.001f)
    }

    @Test
    fun `flat series gets a non-degenerate band and centred line`() {
        val chart = StockChartGeometry.compute(
            history = listOf(point(1, 50.0), point(2, 50.0)),
            width = 100f,
            height = 50f,
        )!!
        assert(chart.maxPrice > chart.minPrice)
        val expectedY = 50f * 0.5f
        assertEquals(expectedY, chart.points[0].y, 0.001f)
        assertEquals(expectedY, chart.points[1].y, 0.001f)
    }

    @Test
    fun `single point is centred horizontally`() {
        val chart = StockChartGeometry.compute(
            history = listOf(point(55, 0.0)),
            width = 200f,
            height = 100f,
        )!!
        assertEquals(100f, chart.points.single().x, 0.001f)
        assertEquals(50f, chart.points.single().y, 0.001f)
    }

    @Test
    fun `nearestIndex picks closest point and tolerates empty chart`() {
        val chart = StockChartGeometry.compute(
            history = listOf(point(1, 1.0), point(2, 2.0), point(3, 3.0)),
            width = 100f,
            height = 100f,
        )!!
        assertEquals(0, StockChartGeometry.nearestIndex(chart, 0f))
        assertEquals(1, StockChartGeometry.nearestIndex(chart, 45f))
        assertEquals(2, StockChartGeometry.nearestIndex(chart, 100f))
        val empty = StockChartGeometry.Chart(emptyList(), 0.0, 0.0, 0L, 0L)
        assertEquals(0, StockChartGeometry.nearestIndex(empty, 10f))
    }

    @Test
    fun `yFraction clamps and handles flat bounds`() {
        assertEquals(0.5f, StockChartGeometry.yFraction(5.0, 5.0, 5.0), 0.0f)
        assertEquals(0f, StockChartGeometry.yFraction(0.0, 0.0, 10.0), 0.0f)
        assertEquals(1f, StockChartGeometry.yFraction(20.0, 0.0, 10.0), 0.0f)
    }
}
