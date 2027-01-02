package com.torn.efficient.core.data

import com.torn.efficient.core.model.AlertDirection
import com.torn.efficient.core.model.PriceAlert

/**
 * Pure price-alert transition logic.
 *
 * Alerts **cross**: a notification fires only on false → true, never while the
 * condition stays true, and the alert automatically re-arms when the price
 * moves back across the threshold. A newly created/edited alert seeds its
 * `conditionMet` with the current price (done by the repository), so an
 * already-satisfied threshold does not notify immediately.
 */
object StockAlertEvaluator {

    data class Triggered(val alert: PriceAlert, val price: Double)

    data class Result(
        /** Only alerts whose state changed; ready to persist. */
        val updated: List<PriceAlert>,
        val triggered: List<Triggered>,
    )

    fun isMet(price: Double, direction: AlertDirection, threshold: Double): Boolean =
        when (direction) {
            AlertDirection.ABOVE -> price >= threshold
            AlertDirection.BELOW -> price <= threshold
        }

    fun evaluate(
        alerts: List<PriceAlert>,
        prices: Map<Int, Double>,
        nowMs: Long,
    ): Result {
        val updated = mutableListOf<PriceAlert>()
        val triggered = mutableListOf<Triggered>()
        for (alert in alerts) {
            if (!alert.enabled) continue
            val price = prices[alert.stockId] ?: continue
            val met = isMet(price, alert.direction, alert.threshold)
            when {
                met && !alert.conditionMet -> {
                    val crossed = alert.copy(
                        conditionMet = true,
                        lastTriggeredAt = nowMs,
                        lastTriggeredPrice = price,
                    )
                    updated += crossed
                    triggered += Triggered(crossed, price)
                }
                !met && alert.conditionMet -> {
                    updated += alert.copy(conditionMet = false)
                }
            }
        }
        return Result(updated = updated, triggered = triggered)
    }
}
