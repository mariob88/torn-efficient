package com.torn.efficient.feature.auctions.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.torn.efficient.core.model.AuctionItemBonus
import com.torn.efficient.core.model.AuctionListing
import com.torn.efficient.core.model.AuctionUniqueItem
import com.torn.efficient.feature.auctions.PriceHistoryState
import com.torn.efficient.feature.auctions.availableBonusValues
import com.torn.efficient.feature.auctions.filterSalesByBonusValues
import com.torn.efficient.feature.auctions.summarizePrices
import com.torn.efficient.ui.Formatting
import com.torn.efficient.ui.rememberClock

/**
 * Per-item price history (plan §7): average / lowest / highest recorded sale
 * price plus the list of recent sales. No chart — the numbers and the list
 * cover "what has this item been fetching lately".
 *
 * The window is capped (the ViewModel fetches up to 200 sales); the sheet
 * always states how many sales the summary is based on and whether older
 * ones exist beyond it. For unique items a bonus-value selector narrows the
 * summary and list to sales carrying a chosen bonus roll (or the tapped
 * listing's exact rolls via "Same as listing").
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriceHistorySheet(
    state: PriceHistoryState,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onToggleSameBonuses: () -> Unit,
    onSelectBonusValue: (Int, Int?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val nowMs = rememberClock(active = !state.isLoading)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp)
                    .size(width = 32.dp, height = 4.dp)
                    .shadow(
                        elevation = 2.dp,
                        shape = RoundedCornerShape(50),
                        ambientColor = Color.Black,
                        spotColor = Color.Black,
                    )
                    .background(
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(50),
                    ),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        ) {
            // Header: item name + type, close button.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = state.itemName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOfNotNull(state.itemType?.token, "price history").joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.bonuses.isNotEmpty()) {
                        Text(
                            text = state.bonuses.joinToString(" · ") { "${it.title} ${it.value}" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close price history")
                }
            }

            if (state.bonuses.isNotEmpty() && !state.isLoading && state.error == null) {
                BonusFilterSection(
                    bonuses = state.bonuses,
                    sales = state.listings,
                    selected = state.bonusValueFilter,
                    onToggleSameBonuses = onToggleSameBonuses,
                    onSelectBonusValue = onSelectBonusValue,
                )
            }

            val displayed = remember(state.listings, state.bonusValueFilter) {
                filterSalesByBonusValues(state.listings, state.bonusValueFilter)
            }
            val summary = remember(displayed) { summarizePrices(displayed) }
            val filtered = state.bonusValueFilter.isNotEmpty()
            when {
                state.isLoading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }

                state.error != null -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = state.error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(onClick = onRetry) { Text("Retry") }
                }

                summary == null -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (filtered && state.listings.isNotEmpty()) {
                            "No sales matching the selected bonus values in this window. Pick Any to see all sales."
                        } else {
                            "No recorded sales for this item yet."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SummaryBox(
                            label = "Average",
                            value = Formatting.money(summary.average),
                            modifier = Modifier.weight(1f),
                            emphasized = true,
                        )
                        SummaryBox(
                            label = "Lowest",
                            value = Formatting.money(summary.lowest),
                            modifier = Modifier.weight(1f),
                        )
                        SummaryBox(
                            label = "Highest",
                            value = Formatting.money(summary.highest),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        text = when {
                            filtered && state.hasOlderSales ->
                                "Based on ${summary.count} matching sales — older sales exist beyond this window."

                            filtered ->
                                "Based on all ${summary.count} matching sales."

                            state.hasOlderSales ->
                                "Based on the ${summary.count} most recent sales — older sales exist beyond this window."

                            else ->
                                "Based on all ${summary.count} recorded sales."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(displayed, key = { it.id }) { listing ->
                            SaleRow(listing, nowMs)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Bonus-roll filter: "Same as listing" selects the tapped item's exact rolls;
 * each bonus also gets an "Any" chip plus the rolled values present in the
 * loaded window (the listing's own roll always included), so e.g. Powerful
 * 15% vs 16% can be compared independently.
 */
@Composable
private fun BonusFilterSection(
    bonuses: List<AuctionItemBonus>,
    sales: List<AuctionListing>,
    selected: Map<Int, Int>,
    onToggleSameBonuses: () -> Unit,
    onSelectBonusValue: (Int, Int?) -> Unit,
) {
    val own = remember(bonuses) { bonuses.associate { it.id to it.value } }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FilterChip(
            selected = selected == own,
            onClick = onToggleSameBonuses,
            label = { Text("Same as listing") },
        )
        bonuses.forEach { bonus ->
            val values = remember(sales, bonus.id, bonus.value) {
                availableBonusValues(sales, bonus.id, bonus.value)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = bonus.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 2.dp),
                )
                FilterChip(
                    selected = bonus.id !in selected,
                    onClick = { onSelectBonusValue(bonus.id, null) },
                    label = { Text("Any") },
                )
                values.forEach { value ->
                    FilterChip(
                        selected = selected[bonus.id] == value,
                        onClick = { onSelectBonusValue(bonus.id, value) },
                        label = { Text(bonusValueLabel(bonus, value)) },
                    )
                }
            }
        }
    }
}

/** "16%" when the bonus description uses percentages, else the raw value. */
private fun bonusValueLabel(bonus: AuctionItemBonus, value: Int): String =
    if (bonus.description.contains("${bonus.value}%")) "$value%" else value.toString()

@Composable
private fun SummaryBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
) {
    val container = if (emphasized) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val labelColor = if (emphasized) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val valueColor = if (emphasized) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.primary
    }
    Surface(
        modifier = modifier.heightIn(min = 84.dp),
        shape = RoundedCornerShape(12.dp),
        color = container,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = labelColor,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = valueColor,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SaleRow(listing: AuctionListing, nowMs: Long) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = Formatting.money(listing.price),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = buildString {
                append(Formatting.dateTime(listing.timestamp, nowMs))
                if (listing.bids > 0) {
                    append(" · ")
                    append(if (listing.bids == 1) "1 bid" else "${listing.bids} bids")
                }
                listing.seller?.let { append(" · Seller: ${it.name}") }
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val stats = (listing.item as? AuctionUniqueItem)?.stats
        if (stats != null) {
            val statLine = buildList {
                stats.damage?.let { add("DMG ${trimSaleStat(it)}") }
                stats.accuracy?.let { add("ACC ${trimSaleStat(it)}") }
            }.joinToString(" · ")
            if (statLine.isNotEmpty()) {
                Text(
                    text = statLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** "5" instead of "5.0" for whole stats; keeps the API decimals otherwise. */
private fun trimSaleStat(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
