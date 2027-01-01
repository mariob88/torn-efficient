package com.torn.efficient.feature.auctions.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.torn.efficient.core.model.AuctionCategory
import com.torn.efficient.core.model.AuctionItemBonus
import com.torn.efficient.core.model.AuctionListing
import com.torn.efficient.core.model.AuctionRarity
import com.torn.efficient.core.model.AuctionUniqueItem
import com.torn.efficient.ui.Formatting

/**
 * One listing row (text-only, plan §10): item name + rarity badge, type line,
 * price / bids / time, seller. Ongoing listings show a countdown; history rows
 * show the end date. Tapping a card opens the item's price history when
 * [onClick] is provided. Own listings (`user/auctionhouse`) omit the seller,
 * so a null seller renders as "Your listing".
 */
@Composable
fun AuctionCard(
    listing: AuctionListing,
    category: AuctionCategory,
    nowMs: Long,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
        ) {
            AuctionCardContent(listing, category, nowMs)
        }
    } else {
        Card(modifier = modifier.fillMaxWidth()) {
            AuctionCardContent(listing, category, nowMs)
        }
    }
}

@Composable
private fun AuctionCardContent(
    listing: AuctionListing,
    category: AuctionCategory,
    nowMs: Long,
) {
    val item = listing.item
    Column(
        Modifier
            .fillMaxWidth()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Name + rarity badge (badge carries text, never colour alone).
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = item?.name ?: "Unknown item",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            RarityBadge((item as? AuctionUniqueItem)?.rarity)
        }

        // Type line: item type (+ weapon/armor subtype for uniques).
        val subType = (item as? AuctionUniqueItem)?.subType
        Text(
            text = buildString {
                append(item?.type?.token ?: "Unknown type")
                if (!subType.isNullOrBlank()) {
                    append(" · ")
                    append(subType)
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Stats line for unique items that carry a stat block.
        val stats = (item as? AuctionUniqueItem)?.stats
        if (stats != null) {
            Text(
                text = buildStatsLine(stats.damage, stats.accuracy, stats.armor, stats.quality),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Bonus titles on unique items; tapping one reveals its description.
        val bonuses = (item as? AuctionUniqueItem)?.bonuses.orEmpty()
        if (bonuses.isNotEmpty()) {
            BonusTitleRow(bonuses)
        }

        Spacer(Modifier.height(2.dp))

        // Price / bids / time row.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = Formatting.money(listing.price),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = buildTimeLine(listing, category, nowMs),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Seller (+ buyer on completed sales). Own listings have no seller.
        val seller = listing.seller
        val buyer = listing.buyer
        Text(
            text = buildString {
                if (seller == null) {
                    append("Your listing")
                } else {
                    append("Seller: ")
                    append(seller.name)
                }
                if (buyer != null) {
                    append(" · Buyer: ")
                    append(buyer.name)
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Wrapping row of bonus title chips; each chip reveals its description on tap. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BonusTitleRow(bonuses: List<AuctionItemBonus>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        bonuses.forEach { bonus -> BonusTitleChip(bonus) }
    }
}

/**
 * Subtle bonus pill. Tapping toggles a small anchored popover with the bonus
 * description; the tap is consumed here so it never opens the card's price
 * history sheet.
 */
@Composable
private fun BonusTitleChip(bonus: AuctionItemBonus) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Text(
            text = bonus.title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .clickable { expanded = !expanded }
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 260.dp)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = bonus.title,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = bonus.description.ifBlank { "No description available." },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Coloured text badge for unique-item rarity; null renders nothing. */
@Composable
private fun RarityBadge(rarity: AuctionRarity?) {
    if (rarity == null) return
    val (background, foreground) = when (rarity) {
        AuctionRarity.YELLOW -> Color(0xFFF1C40F) to Color.Black
        AuctionRarity.ORANGE -> Color(0xFFE67E22) to Color.White
        AuctionRarity.RED -> Color(0xFFC0392B) to Color.White
    }
    Text(
        text = rarity.name.lowercase().replaceFirstChar { it.uppercase() },
        style = MaterialTheme.typography.labelSmall,
        color = foreground,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(background)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** "Ended 3h ago" for ongoing rows past their end; countdown otherwise. */
private fun buildTimeLine(listing: AuctionListing, category: AuctionCategory, nowMs: Long): String {
    val bids = if (listing.bids == 1) "1 bid" else "${listing.bids} bids"
    return when (category) {
        AuctionCategory.ONGOING -> {
            val countdown = Formatting.countdownFrom(listing.timestamp, nowMs)
            "$bids · ${countdown ?: "ended"}"
        }

        AuctionCategory.COMPLETE -> "$bids · ${Formatting.dateTime(listing.timestamp, nowMs)}"
    }
}

/** Compact stat line for unique items; omits missing stats. */
private fun buildStatsLine(damage: Double?, accuracy: Double?, armor: Double?, quality: Double?): String =
    buildList {
        damage?.let { add("DMG ${trimStat(it)}") }
        accuracy?.let { add("ACC ${trimStat(it)}") }
        armor?.let { add("ARM ${trimStat(it)}") }
        quality?.let { add("Q ${trimStat(it)}") }
    }.joinToString(" · ")

/** "5" instead of "5.0" for whole stats; keeps one decimal otherwise. */
private fun trimStat(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
