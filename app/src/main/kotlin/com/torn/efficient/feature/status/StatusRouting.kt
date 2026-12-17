package com.torn.efficient.feature.status

import com.torn.efficient.core.model.Detention
import com.torn.efficient.core.model.DetentionKind
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.ui.browser.GameTarget

/**
 * Destination shared by the Travel at-a-glance card and the header status pill.
 * While in flight Torn opens the current destination's home page (whose shop is
 * shown first); otherwise it opens the Travel page / agency.
 */
internal fun travelTarget(status: UserStatus, nowMs: Long): GameTarget {
    val arrival = status.travel?.arrived
    val travelling = arrival != null && arrival * 1000L > nowMs
    return if (travelling) GameTarget.Home else GameTarget.Travel
}

/**
 * Tap destination of the header status pill. Travelling follows the Travel
 * card rule; hospital/jail statuses open their matching Torn view; other
 * statuses are not linked.
 */
internal fun statusPillTarget(status: UserStatus, nowMs: Long): GameTarget? {
    val arrival = status.travel?.arrived
    val travelling = arrival != null && arrival * 1000L > nowMs
    if (travelling) return travelTarget(status, nowMs)
    return when (Detention.classify(status.status)) {
        DetentionKind.HOSPITAL -> GameTarget.HospitalView
        DetentionKind.JAIL -> GameTarget.JailView
        DetentionKind.NONE -> null
    }
}
