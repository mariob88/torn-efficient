package com.torn.efficient.core.data

import com.torn.efficient.core.model.AlertDirection
import com.torn.efficient.core.model.PriceAlert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StockAlertEvaluatorTest {

    private fun alert(
        id: Long = 1L,
        stockId: Int = 1,
        direction: AlertDirection = AlertDirection.ABOVE,
        threshold: Double = 100.0,
        enabled: Boolean = true,
        conditionMet: Boolean = false,
    ) = PriceAlert(
        id = id,
        stockId = stockId,
        direction = direction,
        threshold = threshold,
        enabled = enabled,
        conditionMet = conditionMet,
    )

    @Test
    fun `above threshold fires only on false to true crossing`() {
        val first = StockAlertEvaluator.evaluate(
            alerts = listOf(alert()),
            prices = mapOf(1 to 100.0),
            nowMs = 500L,
        )
        assertEquals(1, first.triggered.size)
        val fired = first.updated.single()
        assertTrue(fired.conditionMet)
        assertEquals(500L, fired.lastTriggeredAt)
        assertEquals(100.0, fired.lastTriggeredPrice!!, 0.0)

        // While still met, no repeat and no state update.
        val repeat = StockAlertEvaluator.evaluate(
            alerts = listOf(fired),
            prices = mapOf(1 to 120.0),
            nowMs = 600L,
        )
        assertTrue(repeat.triggered.isEmpty())
        assertTrue(repeat.updated.isEmpty())
    }

    @Test
    fun `crossing back re-arms without firing`() {
        val rearm = StockAlertEvaluator.evaluate(
            alerts = listOf(alert(conditionMet = true)),
            prices = mapOf(1 to 99.0),
            nowMs = 600L,
        )
        assertTrue(rearm.triggered.isEmpty())
        assertFalse(rearm.updated.single().conditionMet)

        // Once re-armed, a new crossing fires again.
        val again = StockAlertEvaluator.evaluate(
            alerts = listOf(rearm.updated.single()),
            prices = mapOf(1 to 101.0),
            nowMs = 700L,
        )
        assertEquals(1, again.triggered.size)
        assertEquals(700L, again.triggered.single().alert.lastTriggeredAt)
    }

    @Test
    fun `below threshold fires on crossing downward`() {
        val result = StockAlertEvaluator.evaluate(
            alerts = listOf(alert(direction = AlertDirection.BELOW, threshold = 50.0)),
            prices = mapOf(1 to 49.99),
            nowMs = 10L,
        )
        assertEquals(1, result.triggered.size)
        assertEquals(49.99, result.triggered.single().price, 0.0)
    }

    @Test
    fun `already met alert seeded at creation never fires`() {
        val seeded = alert(conditionMet = true)
        val result = StockAlertEvaluator.evaluate(
            alerts = listOf(seeded),
            prices = mapOf(1 to 150.0),
            nowMs = 100L,
        )
        assertTrue(result.triggered.isEmpty())
        assertTrue(result.updated.isEmpty())
    }

    @Test
    fun `isMet matches inclusive thresholds`() {
        assertTrue(StockAlertEvaluator.isMet(100.0, AlertDirection.ABOVE, 100.0))
        assertFalse(StockAlertEvaluator.isMet(99.99, AlertDirection.ABOVE, 100.0))
        assertTrue(StockAlertEvaluator.isMet(100.0, AlertDirection.BELOW, 100.0))
        assertFalse(StockAlertEvaluator.isMet(100.01, AlertDirection.BELOW, 100.0))
    }

    @Test
    fun `disabled alerts and missing prices are skipped`() {
        val result = StockAlertEvaluator.evaluate(
            alerts = listOf(
                alert(id = 1, enabled = false),
                alert(id = 2, stockId = 2),
            ),
            prices = mapOf(1 to 999.0),
            nowMs = 1L,
        )
        assertTrue(result.triggered.isEmpty())
        assertTrue(result.updated.isEmpty())
    }
}
