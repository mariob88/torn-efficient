package com.torn.efficient.ui.components

import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.torn.efficient.core.model.StatsSortMode

/**
 * The "By stats" cycle control (ADR-009): first tap orders by the
 * third-party battle-stat estimate descending, second ascending, third back
 * to the default order. The arrow in the label makes the active direction
 * visible without opening anything.
 */
@Composable
fun StatsSortChip(mode: StatsSortMode, onCycle: () -> Unit) {
    FilterChip(
        selected = mode != StatsSortMode.OFF,
        onClick = onCycle,
        label = {
            val arrow = when (mode) {
                StatsSortMode.OFF -> ""
                StatsSortMode.DESC -> " ↓"
                StatsSortMode.ASC -> " ↑"
            }
            Text("By stats$arrow", style = MaterialTheme.typography.labelSmall)
        },
    )
}