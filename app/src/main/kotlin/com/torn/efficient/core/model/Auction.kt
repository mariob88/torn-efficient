package com.torn.efficient.core.model

/**
 * Domain model for the read-only Auction House browser.
 *
 * Listings embed the full item (no extra calls). Stackable vs unique is decided
 * at decode time: an item with a `bonuses` array (even empty) is unique.
 */

/** Which side of the market to browse. */
enum class AuctionCategory(val wire: String, val label: String) {
    /** Live listings, globally cached ~15 min by Torn. */
    ONGOING("ongoing", "Ongoing"),

    /** Sales history feed (most recent first by default). */
    COMPLETE("complete", "History"),
    ;

    /**
     * Name of the timestamp cursor parameter the live API uses to page this
     * category (observed 2026-12-29): ongoing sorts ascending so the forward
     * cursor is `from`; complete sorts descending so the older page is behind
     * `to` on `links.prev`.
     */
    val cursorParam: String
        get() = when (this) {
            ONGOING -> "from"
            COMPLETE -> "to"
        }

    companion object {
        /** Lenient parse of the `cat` query parameter; unknown → [COMPLETE]. */
        fun fromWire(value: String?): AuctionCategory =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: COMPLETE
    }
}

/**
 * Torn item type. The wire value is Title Case with spaces ("Energy Drink");
 * [fromWire] matches leniently so a renamed/unknown type degrades to [OTHER]
 * instead of failing the decode.
 */
enum class AuctionItemType(val token: String) {
    ALCOHOL("Alcohol"),
    ARMOR("Armor"),
    ARTIFACT("Artifact"),
    BOOK("Book"),
    BOOSTER("Booster"),
    CANDY("Candy"),
    CAR("Car"),
    CLOTHING("Clothing"),
    COLLECTIBLE("Collectible"),
    DRUG("Drug"),
    ENERGY_DRINK("Energy Drink"),
    ENHANCER("Enhancer"),
    FLOWER("Flower"),
    JEWELRY("Jewelry"),
    MATERIAL("Material"),
    MEDICAL("Medical"),
    OTHER("Other"),
    PLUSHIE("Plushie"),
    SPECIAL("Special"),
    SUPPLY_PACK("Supply Pack"),
    TOOL("Tool"),
    UNUSED("Unused"),
    WEAPON("Weapon"),
    ;

    companion object {
        /** Case/whitespace-insensitive match; null/unknown → null (UI shows raw). */
        fun fromWire(value: String?): AuctionItemType? {
            val trimmed = value?.trim() ?: return null
            return entries.firstOrNull { it.token.equals(trimmed, ignoreCase = true) }
        }
    }
}

/** Rarity of a unique item; absent on the wire means common (not listed). */
enum class AuctionRarity(val token: String) {
    YELLOW("yellow"),
    ORANGE("orange"),
    RED("red"),
    ;

    companion object {
        /** Lenient parse; null/unknown → null (common). */
        fun fromWire(value: String?): AuctionRarity? {
            val trimmed = value?.trim()?.lowercase() ?: return null
            return entries.firstOrNull { it.token == trimmed }
        }
    }
}

/** Reference to a Torn user embedded in a listing (seller / high bidder). */
data class AuctionUserRef(
    val id: Long,
    val name: String,
)

/** Weapon/armor/jewelry stats; fields are nullable (some uniques lack them). */
data class AuctionItemStats(
    val damage: Double?,
    val accuracy: Double?,
    val armor: Double?,
    val quality: Double?,
)

/** One bonus on a unique item. */
data class AuctionItemBonus(
    val id: Int,
    val title: String,
    val description: String,
    val value: Int,
)

/** An auctioned item: stackable (books, blood bags…) or unique (weapon, armor…). */
sealed interface AuctionItem {
    val id: Long
    val uid: Long
    val name: String
    val type: AuctionItemType?
}

/** Stackable item (no bonuses/stats/rarity on the wire). */
data class AuctionStackableItem(
    override val id: Long,
    override val uid: Long,
    override val name: String,
    override val type: AuctionItemType?,
) : AuctionItem

/** Unique item (weapons, armor, jewelry…); [bonuses] may be empty. */
data class AuctionUniqueItem(
    override val id: Long,
    override val uid: Long,
    override val name: String,
    override val type: AuctionItemType?,
    val subType: String?,
    val stats: AuctionItemStats?,
    val bonuses: List<AuctionItemBonus>,
    val rarity: AuctionRarity?,
) : AuctionItem

/**
 * One auction listing. [timestamp] is the auction end time (UNIX seconds):
 * future for ongoing listings, past for complete ones. [price] is the whole-
 * listing bid (there is no quantity; Long — rare uniques exceed Int.MAX_VALUE).
 * [buyer] is null on zero-bid listings.
 */
data class AuctionListing(
    val id: Long,
    val seller: AuctionUserRef?,
    val buyer: AuctionUserRef?,
    val timestamp: Long,
    val price: Long,
    val bids: Int,
    val item: AuctionItem?,
)

/**
 * One page of listings plus the cursor for the next page. [nextCursor] is the
 * `to` query value extracted from `_metadata.links.next`; null means exhausted.
 * [delaySeconds] is the ongoing-side global cache TTL (`auctionhouse_delay`,
 * observed 900) — null on the history tab.
 */
data class AuctionPage(
    val listings: List<AuctionListing>,
    val nextCursor: String?,
    val delaySeconds: Int? = null,
)