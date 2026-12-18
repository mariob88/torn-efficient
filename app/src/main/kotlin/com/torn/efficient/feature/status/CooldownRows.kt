package com.torn.efficient.feature.status

import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.ui.browser.GameTarget

internal const val CooldownCollapsedRowLimit = 3

internal fun visibleCooldownRows(rows: List<TimerRow>, expanded: Boolean): List<TimerRow> =
    if (expanded) rows else rows.take(CooldownCollapsedRowLimit)

internal data class TimerRow(
    val title: String,
    val subtitle: String?,
    val until: Long,
    /** Null rows keep a no-op single tap; a double tap still schedules a timer. */
    val target: GameTarget?,
)

internal fun buildCooldownRows(status: UserStatus, nowMs: Long): List<TimerRow> = buildList {
    status.cooldowns?.drugUntil?.takeIf { it * 1000L > nowMs }?.let {
        add(TimerRow("Drug", "Cooldown", it, GameTarget.Items))
    }
    status.cooldowns?.medicalUntil?.takeIf { it * 1000L > nowMs }?.let {
        add(TimerRow("Medical", "Cooldown", it, target = null))
    }
    status.cooldowns?.boosterUntil?.takeIf { it * 1000L > nowMs }?.let {
        add(TimerRow("Booster", "Cooldown", it, target = null))
    }
    status.education?.let { education ->
        val until = education.until?.takeIf { it * 1000L > nowMs } ?: return@let
        val name = education.courseName ?: education.courseId?.let { "Course #$it" } ?: "In progress"
        add(TimerRow("Education", name, until, GameTarget.Education))
    }
    status.organizedCrime?.let { crime ->
        val until = crime.readyAt?.takeIf { it * 1000L > nowMs }
            ?: crime.expiresAt?.takeIf { it * 1000L > nowMs }
            ?: return@let
        add(TimerRow("Organized crime", "${crime.name} · ${crime.status}", until, GameTarget.FactionCrimes))
    }
}
