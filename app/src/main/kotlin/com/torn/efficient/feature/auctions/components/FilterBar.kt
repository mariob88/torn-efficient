package com.torn.efficient.feature.auctions.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.torn.efficient.core.model.AuctionItemType
import com.torn.efficient.core.model.AuctionRarity
import com.torn.efficient.feature.auctions.AuctionFilterState
import com.torn.efficient.feature.auctions.AuctionSortMode
import com.torn.efficient.feature.auctions.AuctionTimeWindow

/**
 * Collapsible client-side filter panel (plan §6): type, rarity, time window,
 * min bids, sort, name/seller search and price bounds. All filters run over
 * the pages already loaded — there is no server-side filtering beyond `cat`.
 */
@Composable
fun FilterBar(
    filters: AuctionFilterState,
    sortMode: AuctionSortMode,
    onFilters: (AuctionFilterState) -> Unit,
    onSortMode: (AuctionSortMode) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ChipRow(label = "Type") {
            Chip(
                selected = filters.type == null,
                label = "Any",
                onClick = { onFilters(filters.copy(type = null)) },
            )
            AuctionItemType.entries.forEach { type ->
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