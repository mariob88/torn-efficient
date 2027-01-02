package com.torn.efficient.core.api.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTOs for the Auction House endpoints (v2): `market/auctionhouse` (Phase 1)
 * and `market/{itemId}/auctionhouse` (Phase 2).
 *
 * Same lenient convention as [ForumModels]: every field is optional/defaulted
 * so a silent Torn change never crashes decode. The stackable/unique item union
 * has no discriminator, so items decode into one flat DTO — [bonuses] present
 * (even empty) means a unique item (see `AuctionMappers`).
 *
 * Note: item `type` arrives as Title Case on the wire ("Energy Drink"); it is
 * kept as a raw string here and mapped leniently to the domain enum, so an
 * unknown/renamed type degrades instead of failing the whole response.
 */

/** `market/auctionhouse` envelope (cat=ongoing|complete). */
@Serializable
data class AuctionHouseResponseDto(
    val auctionhouse: List<AuctionListingDto>? = null,
    /** Present on cat=ongoing only: when the global cache was last refreshed. */
    val auctionhouse_timestamp: Int? = null,
    /** Present on cat=ongoing only: global cache TTL in seconds (observed 900). */
    val auctionhouse_delay: Int? = null,
    @SerialName("_metadata") val metadata: ApiMetadataDto? = null,
)

/** One auction listing. `seller` is absent on `/user/auctionhouse` (Phase 3). */
@Serializable
data class AuctionListingDto(
    val id: Long? = null,
    val seller: AuctionUserRefDto? = null,
    /** High bidder; null/absent on zero-bid ongoing listings. */
    val buyer: AuctionUserRefDto? = null,
    /** Auction end time (UNIX seconds). */
    val timestamp: Long? = null,
    /**
     * Current bid / final price — whole listing, there is no quantity.
     * Long, not Int: rare uniques sell for billions of TC (> Int.MAX_VALUE).
     */
    val price: Long? = null,
    val bids: Int? = null,
    val item: AuctionItemDto? = null,
)

/** User stub embedded in a listing (seller / high bidder). */
@Serializable
data class AuctionUserRefDto(
    val id: Long? = null,
    val name: String? = null,
)

/**
 * Flat item DTO covering both stackables (books, blood bags…) and uniques
 * (weapons, armor…). Unique items always carry [bonuses] (possibly empty) plus
 * nullable [stats]/[rarity]; stackables carry none of those.
 */
@Serializable
data class AuctionItemDto(
    val id: Long? = null,
    val uid: Long? = null,
    val name: String? = null,
    /** Title Case on the wire ("Energy Drink"); mapped leniently to the domain enum. */
    val type: String? = null,
    /** Weapon/armor subtype ("Pistol", "Slashing"…); null for other types. */
    val sub_type: String? = null,
    val stats: AuctionItemStatsDto? = null,
    /** Present (even empty) on unique items; absent on stackables. */
    val bonuses: List<AuctionItemBonusDto>? = null,
    /** "yellow" | "orange" | "red"; absent/null means common. */
    val rarity: String? = null,
)

/** Weapon/armor/jewelry stat block; every field nullable (some jewelry lacks stats). */
@Serializable
data class AuctionItemStatsDto(
    val damage: Double? = null,
    val accuracy: Double? = null,
    val armor: Double? = null,
    val quality: Double? = null,
)

/** One item bonus entry. */
@Serializable
data class AuctionItemBonusDto(
    val id: Int? = null,
    val title: String? = null,
    val description: String? = null,
    val value: Int? = null,
)