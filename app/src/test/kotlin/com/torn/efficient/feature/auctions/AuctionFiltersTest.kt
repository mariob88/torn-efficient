package com.torn.efficient.feature.auctions

import com.torn.efficient.core.model.AuctionCategory
import com.torn.efficient.core.model.AuctionItem
import com.torn.efficient.core.model.AuctionItemBonus
import com.torn.efficient.core.model.AuctionItemStats
import com.torn.efficient.core.model.AuctionItemType
import com.torn.efficient.core.model.AuctionListing
import com.torn.efficient.core.model.AuctionRarity
import com.torn.efficient.core.model.AuctionStackableItem
import com.torn.efficient.core.model.AuctionUniqueItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure filter/sort tests for the Auction House browser (plan §10). No
 * Android, no network: the functions under test are top-level in
 * [AuctionFilters].
 */
class AuctionFiltersTest {

    private val now = 1_700_000_000L

    private fun listing(
        id: Long,
        price: Long = 100,
        bids: Int = 0,
        timestamp: Long = now + 3_600,
        item: AuctionItem? = null,
        sellerName: String? = "Seller$id",
    ) = AuctionListing(
        id = id,
        seller = sellerName?.let { com.torn.efficient.core.model.AuctionUserRef(1L, it) },
        buyer = null,
        timestamp = timestamp,
        price = price,
        bids = bids,
        item = item,
    )

    private fun stackable(name: String = "Energy Drink", type: AuctionItemType? = AuctionItemType.ENERGY_DRINK) =
        AuctionStackableItem(id = 1L, uid = 0L, name = name, type = type)

    private fun unique(
        name: String = "Unique Thing",
        type: AuctionItemType? = AuctionItemType.WEAPON,
        rarity: AuctionRarity? = AuctionRarity.RED,
        stats: AuctionItemStats? = null,
        bonuses: List<AuctionItemBonus> = emptyList(),
    ) = AuctionUniqueItem(
        id = 2L,
        uid = 100L,
        name = name,
        type = type,
        subType = null,
        stats = stats,
        bonuses = bonuses,
        rarity = rarity,
    )

    private fun bonus(id: Int, title: String = "Bonus$id", value: Int = 10) =
        AuctionItemBonus(id = id, title = title, description = "$title desc", value = value)

    // --- Empty filters pass everything through ---

    @Test
    fun `empty filters return the input list unchanged`() {
        val list = listOf(listing(1), listing(2))
        val result = applyAuctionFilters(list, AuctionFilterState(), AuctionCategory.ONGOING, now)
        assertEquals(list, result)
    }

    // --- Type / rarity ---

    @Test
    fun `type filter keeps only matching item type`() {
        val list = listOf(
            listing(1, item = stackable()),
            listing(2, item = unique()),
            listing(3, item = null),
        )
        val filters = AuctionFilterState(type = AuctionItemType.WEAPON)
        val result = applyAuctionFilters(list, filters, AuctionCategory.ONGOING, now)
        assertEquals(listOf(2L), result.map { it.id })
    }

    @Test
    fun `rarity filter keeps only matching unique items`() {
        val list = listOf(
            listing(1, item = unique(rarity = AuctionRarity.RED)),
            listing(2, item = unique(rarity = AuctionRarity.YELLOW)),
            listing(3, item = stackable()),
        )
        val filters = AuctionFilterState(rarity = AuctionRarity.RED)
        val result = applyAuctionFilters(list, filters, AuctionCategory.ONGOING, now)
        assertEquals(listOf(1L), result.map { it.id })
    }

    // --- Bonuses ---

    @Test
    fun `bonus filter matches any selected bonus`() {
        val list = listOf(
            listing(1, item = unique(bonuses = listOf(bonus(1)))),
            listing(2, item = unique(bonuses = listOf(bonus(2)))),
            listing(3, item = unique(bonuses = listOf(bonus(1), bonus(2)))),
            listing(4, item = unique(bonuses = listOf(bonus(3)))),
            listing(5, item = stackable()),
        )
        val filters = AuctionFilterState(bonusIds = setOf(1, 2))
        val result = applyAuctionFilters(list, filters, AuctionCategory.ONGOING, now)
        assertEquals(listOf(1L, 2L, 3L), result.map { it.id })
    }

    @Test
    fun `bonus filter keeps only listings carrying the selected bonus`() {
        val list = listOf(
            listing(1, item = unique(bonuses = listOf(bonus(17, "Impenetrable", 21)))),
            listing(2, item = unique(bonuses = listOf(bonus(68, "Powerful", 15)))),
        )
        val filters = AuctionFilterState(bonusIds = setOf(17))
        val result = applyAuctionFilters(list, filters, AuctionCategory.ONGOING, now)
        assertEquals(listOf(1L), result.map { it.id })
    }

    @Test
    fun `available bonuses are deduplicated by id and sorted by title`() {
        val list = listOf(
            listing(1, item = unique(bonuses = listOf(bonus(68, "Powerful", 15), bonus(17, "Impenetrable", 21)))),
            listing(2, item = unique(bonuses = listOf(bonus(17, "Impenetrable", 23)))),
            listing(3, item = stackable()),
        )
        assertEquals(
            listOf(AuctionBonusOption(17, "Impenetrable"), AuctionBonusOption(68, "Powerful")),
            availableBonuses(list),
        )
    }

    // --- Damage / accuracy ranges ---

    @Test
    fun `damage range is inclusive and excludes items without damage`() {
        val list = listOf(
            listing(1, item = unique(stats = AuctionItemStats(damage = 10.0, accuracy = null, armor = null, quality = null))),
            listing(2, item = unique(stats = AuctionItemStats(damage = 50.0, accuracy = null, armor = null, quality = null))),
            listing(3, item = unique(stats = AuctionItemStats(damage = 90.0, accuracy = null, armor = null, quality = null))),
            listing(4, item = unique(stats = AuctionItemStats(damage = null, accuracy = 40.0, armor = null, quality = null))),
            listing(5, item = stackable()),
        )
        val filters = AuctionFilterState(damageRange = 10f..50f)
        val result = applyAuctionFilters(list, filters, AuctionCategory.ONGOING, now)
        assertEquals(listOf(1L, 2L), result.map { it.id })
    }

    @Test
    fun `accuracy range filters uniques and excludes items without accuracy`() {
        val list = listOf(
            listing(1, item = unique(stats = AuctionItemStats(damage = null, accuracy = 30.0, armor = null, quality = null))),
            listing(2, item = unique(stats = AuctionItemStats(damage = null, accuracy = 70.0, armor = null, quality = null))),
            listing(3, item = unique(stats = AuctionItemStats(damage = 60.0, accuracy = null, armor = null, quality = null))),
        )
        val filters = AuctionFilterState(accuracyRange = 25.5f..65.0f)
        val result = applyAuctionFilters(list, filters, AuctionCategory.ONGOING, now)
        assertEquals(listOf(1L), result.map { it.id })
    }

    @Test
    fun `stat slider bounds round up to the next ten with a minimum fallback`() {
        assertEquals(AuctionStatBounds(10f, 10f), statSliderBounds(emptyList()))
        val list = listOf(
            listing(1, item = unique(stats = AuctionItemStats(damage = 90.27, accuracy = 70.23, armor = null, quality = null))),
            listing(2, item = unique(stats = AuctionItemStats(damage = 12.0, accuracy = 5.0, armor = null, quality = null))),
        )
        assertEquals(AuctionStatBounds(100f, 80f), statSliderBounds(list))
    }

    // --- Price / bids ---

    @Test
    fun `price bounds are inclusive`() {
        val list = listOf(
            listing(1, price = 50),
            listing(2, price = 100),
            listing(3, price = 200),
        )
        val filters = AuctionFilterState(minPrice = 100, maxPrice = 200)
        val result = applyAuctionFilters(list, filters, AuctionCategory.ONGOING, now)
        assertEquals(listOf(2L, 3L), result.map { it.id })
    }

    @Test
    fun `min bids filter`() {
        val list = listOf(listing(1, bids = 0), listing(2, bids = 5), listing(3, bids = 10))
        val filters = AuctionFilterState(minBids = 5)
        val result = applyAuctionFilters(list, filters, AuctionCategory.ONGOING, now)
        assertEquals(listOf(2L, 3L), result.map { it.id })
    }

    // --- Name / seller search ---

    @Test
    fun `name query is case-insensitive substring match`() {
        val list = listOf(
            listing(1, item = stackable(name = "Blood Bag (red)")),
            listing(2, item = stackable(name = "Energy Drink")),
        )
        val filters = AuctionFilterState(nameQuery = "BLOOD")
        val result = applyAuctionFilters(list, filters, AuctionCategory.ONGOING, now)
        assertEquals(listOf(1L), result.map { it.id })
    }

    @Test
    fun `seller query matches case-insensitively`() {
        val list = listOf(
            listing(1, sellerName = "Alice"),
            listing(2, sellerName = "Bob"),
        )
        val filters = AuctionFilterState(sellerQuery = "ali")
        val result = applyAuctionFilters(list, filters, AuctionCategory.ONGOING, now)
        assertEquals(listOf(1L), result.map { it.id })
    }

    // --- Time windows ---

    @Test
    fun `ongoing time window keeps listings ending within the window`() {
        val list = listOf(
            listing(1, timestamp = now + 60), // ends in 1 min
            listing(2, timestamp = now + 7_300), // ends in ~2h+
        )
        val filters = AuctionFilterState(timeWindow = AuctionTimeWindow.HOURS_2)
        val result = applyAuctionFilters(list, filters, AuctionCategory.ONGOING, now)
        assertEquals(listOf(1L), result.map { it.id })
    }

    @Test
    fun `history time window keeps listings ended within the window`() {
        val list = listOf(
            listing(1, timestamp = now - 60), // ended 1 min ago
            listing(2, timestamp = now - 90_000), // ended ~25h ago
        )
        val filters = AuctionFilterState(timeWindow = AuctionTimeWindow.HOURS_24)
        val result = applyAuctionFilters(list, filters, AuctionCategory.COMPLETE, now)
        assertEquals(listOf(1L), result.map { it.id })
    }

    @Test
    fun `any window keeps everything`() {
        val list = listOf(listing(1, timestamp = 0), listing(2, timestamp = now + 999_999))
        val filters = AuctionFilterState(timeWindow = AuctionTimeWindow.ANY)
        val result = applyAuctionFilters(list, filters, AuctionCategory.ONGOING, now)
        assertEquals(2, result.size)
    }

    // --- Sorting ---

    @Test
    fun `ongoing end-time sort is soonest first`() {
        val list = listOf(
            listing(1, timestamp = now + 7_200),
            listing(2, timestamp = now + 60),
            listing(3, timestamp = now + 3_600),
        )
        val result = sortAuctions(list, AuctionSortMode.END_TIME, AuctionCategory.ONGOING)
        assertEquals(listOf(2L, 3L, 1L), result.map { it.id })
    }

    @Test
    fun `history end-time sort is most recent first`() {
        val list = listOf(
            listing(1, timestamp = now - 7_200),
            listing(2, timestamp = now - 60),
            listing(3, timestamp = now - 3_600),
        )
        val result = sortAuctions(list, AuctionSortMode.END_TIME, AuctionCategory.COMPLETE)
        assertEquals(listOf(2L, 3L, 1L), result.map { it.id })
    }

    @Test
    fun `price sorts are descending and ascending`() {
        val list = listOf(listing(1, price = 10), listing(2, price = 30), listing(3, price = 20))
        assertEquals(
            listOf(2L, 3L, 1L),
            sortAuctions(list, AuctionSortMode.PRICE_DESC, AuctionCategory.ONGOING).map { it.id },
        )
        assertEquals(
            listOf(1L, 3L, 2L),
            sortAuctions(list, AuctionSortMode.PRICE_ASC, AuctionCategory.ONGOING).map { it.id },
        )
    }

    @Test
    fun `bids sort is descending`() {
        val list = listOf(listing(1, bids = 1), listing(2, bids = 9), listing(3, bids = 5))
        assertEquals(
            listOf(2L, 3L, 1L),
            sortAuctions(list, AuctionSortMode.BIDS, AuctionCategory.ONGOING).map { it.id },
        )
    }

    @Test
    fun `stat sorts put items without the stat last`() {
        val stats = AuctionItemStats(damage = 5.0, accuracy = null, armor = null, quality = null)
        val list = listOf(
            listing(1, item = stackable()), // no stats at all
            listing(2, item = unique(stats = stats)),
            listing(3, item = unique(stats = AuctionItemStats(null, null, null, null))),
        )
        val result = sortAuctions(list, AuctionSortMode.DAMAGE, AuctionCategory.ONGOING)
        // The one real damage stat first; the stat-less ones follow (stable order).
        assertEquals(2L, result[0].id)
        assertEquals(listOf(1L, 3L), listOf(result[1].id, result[2].id).sorted())
    }

    @Test
    fun `sorts are stable for equal keys`() {
        val list = listOf(listing(1, price = 100), listing(2, price = 100), listing(3, price = 100))
        val result = sortAuctions(list, AuctionSortMode.PRICE_DESC, AuctionCategory.ONGOING)
        assertEquals(listOf(1L, 2L, 3L), result.map { it.id })
    }

    // --- Filter state ---

    @Test
    fun `activeCount tracks the number of set filters`() {
        assertTrue(AuctionFilterState().isEmpty)
        assertEquals(0, AuctionFilterState().activeCount)
        val filters = AuctionFilterState(
            type = AuctionItemType.WEAPON,
            minPrice = 1,
            nameQuery = "x",
        )
        assertEquals(3, filters.activeCount)
        assertTrue(!filters.isEmpty)
    }

    @Test
    fun `activeCount includes bonus and stat range filters`() {
        val filters = AuctionFilterState(
            bonusIds = setOf(1),
            damageRange = 10f..50f,
            accuracyRange = 0f..40f,
        )
        assertEquals(3, filters.activeCount)
        assertTrue(!filters.isEmpty)
    }
}