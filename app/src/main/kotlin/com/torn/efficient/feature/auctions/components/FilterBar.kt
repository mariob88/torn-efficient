package com.torn.efficient.feature.auctions.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.torn.efficient.core.model.AuctionItemType
import com.torn.efficient.core.model.AuctionRarity
import com.torn.efficient.feature.auctions.AuctionBonusOption
import com.torn.efficient.feature.auctions.AuctionFilterState
import com.torn.efficient.feature.auctions.AuctionSortMode
import com.torn.efficient.feature.auctions.AuctionStatBounds
import com.torn.efficient.feature.auctions.AuctionTimeWindow
import java.util.Locale

/** "Any" stays first; Weapon and Armor are promoted ahead of the rest. */
private val TYPE_CHIP_ORDER: List<AuctionItemType> =
    listOf(AuctionItemType.WEAPON, AuctionItemType.ARMOR) +
        AuctionItemType.entries.filter {
            it != AuctionItemType.WEAPON && it != AuctionItemType.ARMOR
        }

/**
 * Collapsible client-side filter panel (plan §6): type, rarity, bonuses,
 * damage/accuracy ranges, time window, min bids, sort, name/seller search and
 * price bounds. All filters run over the pages already loaded — there is no
 * server-side filtering beyond `cat`.
 */
@Composable
fun FilterBar(
    filters: AuctionFilterState,
    sortMode: AuctionSortMode,
    availableBonuses: List<AuctionBonusOption>,
    statBounds: AuctionStatBounds,
    onFilters: (AuctionFilterState) -> Unit,
    onSortMode: (AuctionSortMode) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            // Cap + scroll: the panel is tall (chips, sliders, text fields); without
            // this it overflows the screen and the bottom filters are unreachable.
            .heightIn(max = 480.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ChipRow(label = "Type") {
            Chip(
                selected = filters.type == null,
                label = "Any",
                onClick = { onFilters(filters.copy(type = null)) },
            )
            TYPE_CHIP_ORDER.forEach { type ->
                Chip(
                    selected = filters.type == type,
                    label = type.token,
                    onClick = {
                        onFilters(filters.copy(type = if (filters.type == type) null else type))
                    },
                )
            }
        }

        ChipRow(label = "Rarity") {
            Chip(
                selected = filters.rarity == null,
                label = "Any",
                onClick = { onFilters(filters.copy(rarity = null)) },
            )
            AuctionRarity.entries.forEach { rarity ->
                Chip(
                    selected = filters.rarity == rarity,
                    label = rarity.name.lowercase().replaceFirstChar { it.uppercase() },
                    onClick = {
                        onFilters(filters.copy(rarity = if (filters.rarity == rarity) null else rarity))
                    },
                )
            }
        }

        BonusFilterDropdown(
            options = availableBonuses,
            selectedIds = filters.bonusIds,
            onSelectedIds = { ids -> onFilters(filters.copy(bonusIds = ids)) },
        )

        StatRangeSlider(
            label = "Damage",
            range = filters.damageRange,
            upperBound = statBounds.damageMax,
            onChange = { range -> onFilters(filters.copy(damageRange = range)) },
        )

        StatRangeSlider(
            label = "Accuracy",
            range = filters.accuracyRange,
            upperBound = statBounds.accuracyMax,
            onChange = { range -> onFilters(filters.copy(accuracyRange = range)) },
        )

        ChipRow(label = "Ends") {
            AuctionTimeWindow.entries.forEach { window ->
                Chip(
                    selected = filters.timeWindow == window,
                    label = window.label,
                    onClick = { onFilters(filters.copy(timeWindow = window)) },
                )
            }
        }

        ChipRow(label = "Min bids") {
            val options = listOf(0, 1, 5, 10, 20)
            options.forEach { min ->
                Chip(
                    selected = filters.minBids == min,
                    label = if (min == 0) "Any" else "$min+",
                    onClick = { onFilters(filters.copy(minBids = min)) },
                )
            }
        }

        ChipRow(label = "Sort") {
            AuctionSortMode.entries.forEach { mode ->
                Chip(
                    selected = sortMode == mode,
                    label = mode.label,
                    onClick = { onSortMode(mode) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = filters.nameQuery,
                onValueChange = { text -> onFilters(filters.copy(nameQuery = text)) },
                label = { Text("Item name") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = filters.sellerQuery,
                onValueChange = { text -> onFilters(filters.copy(sellerQuery = text)) },
                label = { Text("Seller") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = filters.minPrice?.toString() ?: "",
                onValueChange = { text -> onFilters(filters.copy(minPrice = text.toLongOrNull())) },
                label = { Text("Min price (TC)") },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = filters.maxPrice?.toString() ?: "",
                onValueChange = { text -> onFilters(filters.copy(maxPrice = text.toLongOrNull())) },
                label = { Text("Max price (TC)") },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
        }

        if (!filters.isEmpty) {
            TextButton(onClick = onClear) { Text("Clear filters") }
        }
    }
}

/** Labelled, horizontally scrollable chip row. */
@Composable
private fun ChipRow(
    label: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun Chip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
    )
}

/**
 * Multi-select bonus dropdown over the bonuses present in the loaded listings.
 * Matches listings that carry **any** of the selected bonuses (most unique
 * items only have one bonus, so "all" would nearly always be empty).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BonusFilterDropdown(
    options: List<AuctionBonusOption>,
    selectedIds: Set<Int>,
    onSelectedIds: (Set<Int>) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedTitles = options.filter { it.id in selectedIds }.map { it.title }
    val summary = when {
        selectedIds.isEmpty() -> "Any"
        selectedTitles.isEmpty() -> "${selectedIds.size} selected"
        selectedTitles.size <= 2 -> selectedTitles.joinToString(", ")
        else -> "${selectedTitles.take(2).joinToString(", ")} +${selectedTitles.size - 2}"
    }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = summary,
            onValueChange = {},
            readOnly = true,
            label = { Text("Bonuses (any)") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            if (options.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("No bonuses in loaded listings") },
                    onClick = {},
                    enabled = false,
                )
            } else {
                if (selectedIds.isNotEmpty()) {
                    DropdownMenuItem(
                        text = { Text("Clear selection") },
                        onClick = { onSelectedIds(emptySet()) },
                    )
                }
                options.forEach { option ->
                    val checked = option.id in selectedIds
                    DropdownMenuItem(
                        text = { Text(option.title) },
                        leadingIcon = { Checkbox(checked = checked, onCheckedChange = null) },
                        onClick = {
                            onSelectedIds(
                                if (checked) selectedIds - option.id else selectedIds + option.id,
                            )
                        },
                    )
                }
            }
        }
    }
}

/** Dual-thumb range slider for one item stat; full range = filter off (null). */
@Composable
private fun StatRangeSlider(
    label: String,
    range: ClosedFloatingPointRange<Float>?,
    upperBound: Float,
    onChange: (ClosedFloatingPointRange<Float>?) -> Unit,
) {
    val upper = upperBound.coerceAtLeast(1f)
    val current = range
        ?.let {
            it.start.coerceIn(0f, upper)..it.endInclusive.coerceIn(0f, upper)
        }
        ?.takeIf { it.start <= it.endInclusive }
        ?: (0f..upper)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = if (range == null) {
                "$label: any"
            } else {
                "$label: ${formatStat(current.start)} – ${formatStat(current.endInclusive)}"
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RangeSlider(
            value = current,
            onValueChange = { next ->
                val full = next.start <= 0.001f && next.endInclusive >= upper - 0.001f
                onChange(if (full) null else next)
            },
            valueRange = 0f..upper,
        )
    }
}

private fun formatStat(value: Float): String =
    if (value % 1f == 0f) value.toInt().toString() else String.format(Locale.US, "%.1f", value)