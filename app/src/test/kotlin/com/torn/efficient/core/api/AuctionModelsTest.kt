package com.torn.efficient.core.api

import com.torn.efficient.core.api.model.AuctionHouseResponseDto
import com.torn.efficient.core.data.mapper.toDomain
import com.torn.efficient.core.model.AuctionCategory
import com.torn.efficient.core.model.AuctionItemType
import com.torn.efficient.core.model.AuctionRarity
import com.torn.efficient.core.model.AuctionStackableItem
import com.torn.efficient.core.model.AuctionUniqueItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * DTO decode + mapper tests for the Auction House wire format (plan §10).
 *
 * Fixtures mirror the shapes observed on `market/auctionhouse`: stackable
 * items carry no bonuses key, unique items always carry one (possibly empty),
 * `buyer` is null on zero-bid listings, and item `type` arrives Title Case.
 */
class AuctionModelsTest {

    private fun decode(json: String): AuctionHouseResponseDto =
        TornJson.decodeFromString<AuctionHouseResponseDto>(json)

    // --- Stackable vs unique discriminator ---

    @Test
    fun `stackable item without bonuses decodes as stackable`() {
        val json = """
            {"auctionhouse": [{
              "id": 111, "seller": {"id": 1, "name": "Alice"}, "buyer": null,
              "timestamp": 1700000000, "price": 500000, "bids": 3,
              "item": {"id": 163, "name": "Energy Drink", "type": "Energy Drink"}
            }]}
        """.trimIndent()
        val dto = decode(json)
        val listing = dto.auctionhouse!!.single().toDomain()
        val item = listing.item as AuctionStackableItem
        assertEquals(111L, listing.id)
        assertEquals("Energy Drink", item.name)
        assertEquals(AuctionItemType.ENERGY_DRINK, item.type)
        assertNull(listing.buyer)
    }

    @Test
    fun `unique item with bonuses decodes as unique`() {
        val json = """
            {"auctionhouse": [{
              "id": 222, "seller": {"id": 2, "name": "Bob"}, "buyer": {"id": 3, "name": "Carol"},
              "timestamp": 1700000100, "price": 2500000, "bids": 7,
              "item": {
                "id": 14, "uid": 987654, "name": "DNA Lab", "type": "Toy",
                "sub_type": null, "rarity": "yellow",
                "stats": null,
                "bonuses": [{"id": 1, "title": "Damage", "description": "+5", "value": 5}]
              }
            }]}
        """.trimIndent()
        val dto = decode(json)
        val listing = dto.auctionhouse!!.single().toDomain()
        val item = listing.item as AuctionUniqueItem
        assertEquals(987654L, item.uid)
        assertEquals(AuctionRarity.YELLOW, item.rarity)
        assertEquals(1, item.bonuses.size)
        assertEquals("Damage", item.bonuses[0].title)
        assertEquals("Carol", listing.buyer?.name)
    }

    @Test
    fun `empty bonuses array still marks a unique item`() {
        val json = """
            {"auctionhouse": [{
              "id": 333, "seller": null, "buyer": null,
              "timestamp": 1700000200, "price": 100, "bids": 0,
              "item": {"id": 1, "uid": 2, "name": "Plain Unique", "type": "Other", "bonuses": []}
            }]}
        """.trimIndent()
        val dto = decode(json)
        val listing = dto.auctionhouse!!.single().toDomain()
        assertTrue(listing.item is AuctionUniqueItem)
        assertEquals(0, (listing.item as AuctionUniqueItem).bonuses.size)
    }

    // --- Lenient enum parsing ---

    @Test
    fun `unknown item type degrades to null instead of failing decode`() {
        val json = """
            {"auctionhouse": [{
              "id": 444, "timestamp": 1700000300, "price": 1, "bids": 0,
              "item": {"id": 9, "name": "Mystery", "type": "Brand New Type"}
            }]}
        """.trimIndent()
        val dto = decode(json)
        val item = dto.auctionhouse!!.single().toDomain().item
        assertNotNull(item)
        assertNull(item!!.type)
    }

    @Test
    fun `title case type maps to domain enum leniently`() {
        val json = """
            {"auctionhouse": [{
              "id": 555, "timestamp": 1700000400, "price": 1, "bids": 0,
              "item": {"id": 10, "name": "X", "type": "energy drink"}
            }]}
        """.trimIndent()
        val dto = decode(json)
        val item = dto.auctionhouse!!.single().toDomain().item
        assertEquals(AuctionItemType.ENERGY_DRINK, item?.type)
    }

    @Test
    fun `unknown rarity degrades to null`() {
        val json = """
            {"auctionhouse": [{
              "id": 666, "timestamp": 1700000500, "price": 1, "bids": 0,
              "item": {"id": 11, "name": "X", "type": "Weapon", "rarity": "purple", "bonuses": []}
            }]}
        """.trimIndent()
        val dto = decode(json)
        val item = dto.auctionhouse!!.single().toDomain().item as AuctionUniqueItem
        assertNull(item.rarity)
    }

    @Test
    fun `category fromWire is lenient`() {
        assertEquals(AuctionCategory.ONGOING, AuctionCategory.fromWire("ongoing"))
        assertEquals(AuctionCategory.COMPLETE, AuctionCategory.fromWire("COMPLETE"))
        assertEquals(AuctionCategory.COMPLETE, AuctionCategory.fromWire(null))
        assertEquals(AuctionCategory.COMPLETE, AuctionCategory.fromWire("bogus"))
    }

    // --- Pagination cursor extraction ---

    @Test
    fun `extractCursorParam pulls the named parameter from a link`() {
        // Live wire 2026-12-29: ongoing pages forward with from=, complete
        // pages back with to= (on links.prev).
        val ongoingNext = "https://api.torn.com/v2/market/auctionhouse?&limit=100&cat=ongoing&sort=asc&from=1798576635"
        assertEquals("1798576635", extractCursorParam(ongoingNext, "from"))
        val completePrev = "https://api.torn.com/v2/market/auctionhouse?&limit=100&sort=desc&to=1798531756"
        assertEquals("1798531756", extractCursorParam(completePrev, "to"))
        assertNull(extractCursorParam(ongoingNext, "to"))
    }

    @Test
    fun `extractCursorParam returns null for missing or malformed links`() {
        assertNull(extractCursorParam(null, "from"))
        assertNull(extractCursorParam("", "from"))
        assertNull(extractCursorParam("https://api.torn.com/v2/market/auctionhouse?cat=ongoing", "from"))
        assertNull(extractCursorParam("not a url", "from"))
    }

    @Test
    fun `billion-TC price decodes as Long`() {
        // Regression: rare uniques sell for > Int.MAX_VALUE TC (observed live
        // 2026-12-29, e.g. 8330869620); an Int price field fails the whole decode.
        val json = """
            {"auctionhouse": [{
              "id": 777, "timestamp": 1700000600, "price": 8330869620, "bids": 17,
              "item": {"id": 683, "uid": 1, "name": "Rare Unique", "type": "Weapon", "bonuses": []}
            }]}
        """.trimIndent()
        val dto = decode(json)
        assertEquals(8330869620L, dto.auctionhouse!!.single().toDomain().price)
    }

    @Test
    fun `metadata links and delay fields decode`() {
        val json = """
            {
              "auctionhouse": [],
              "auctionhouse_timestamp": 1700000000,
              "auctionhouse_delay": 900,
              "_metadata": {
                "links": {
                  "prev": null,
                  "next": "https://api.torn.com/v2/market/auctionhouse?&limit=100&cat=ongoing&sort=asc&from=42"
                },
                "page": 1
              }
            }
        """.trimIndent()
        val dto = decode(json)
        assertEquals(900, dto.auctionhouse_delay)
        assertEquals("42", extractCursorParam(dto.metadata?.links?.next, "from"))
    }
}