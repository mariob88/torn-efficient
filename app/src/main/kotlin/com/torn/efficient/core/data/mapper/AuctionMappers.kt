package com.torn.efficient.core.data.mapper

import com.torn.efficient.core.api.model.AuctionItemBonusDto
import com.torn.efficient.core.api.model.AuctionItemDto
import com.torn.efficient.core.api.model.AuctionItemStatsDto
import com.torn.efficient.core.api.model.AuctionListingDto
import com.torn.efficient.core.api.model.AuctionUserRefDto
import com.torn.efficient.core.model.AuctionItem
import com.torn.efficient.core.model.AuctionItemBonus
import com.torn.efficient.core.model.AuctionItemStats
import com.torn.efficient.core.model.AuctionItemType
import com.torn.efficient.core.model.AuctionListing
import com.torn.efficient.core.model.AuctionRarity
import com.torn.efficient.core.model.AuctionStackableItem
import com.torn.efficient.core.model.AuctionUniqueItem
import com.torn.efficient.core.model.AuctionUserRef

/** DTO → domain mappers for the Auction House (see [com.torn.efficient.core.model.AuctionListing]). */

internal fun AuctionUserRefDto.toDomain(): AuctionUserRef = AuctionUserRef(
    id = id ?: 0L,
    name = name ?: "Unknown",
)

internal fun AuctionItemStatsDto.toDomain(): AuctionItemStats = AuctionItemStats(
    damage = damage,
    accuracy = accuracy,
    armor = armor,
    quality = quality,
)

internal fun AuctionItemBonusDto.toDomain(): AuctionItemBonus = AuctionItemBonus(
    id = id ?: 0,
    title = title ?: "",
    description = description ?: "",
    value = value ?: 0,
)

/**
 * Flat DTO → sealed domain item. `bonuses != null` (even empty) is the
 * discriminator for unique items; stackables carry no bonuses key at all.
 */
internal fun AuctionItemDto.toDomain(): AuctionItem {
    val baseType = type?.let { AuctionItemType.fromWire(it) }
    val bonusesList = bonuses
    return if (bonusesList != null) {
        AuctionUniqueItem(
            id = id ?: 0L,
            uid = uid ?: 0L,
            name = name ?: "Unknown",
            type = baseType,
            subType = sub_type,
            stats = stats?.toDomain(),
            bonuses = bonusesList.map { it.toDomain() },
            rarity = AuctionRarity.fromWire(rarity),
        )
    } else {
        AuctionStackableItem(
            id = id ?: 0L,
            uid = uid ?: 0L,
            name = name ?: "Unknown",
            type = baseType,
        )
    }
}

internal fun AuctionListingDto.toDomain(): AuctionListing = AuctionListing(
    id = id ?: 0L,
    seller = seller?.toDomain(),
    buyer = buyer?.toDomain(),
    timestamp = timestamp ?: 0L,
    price = price ?: 0L,
    bids = bids ?: 0,
    item = item?.toDomain(),
)