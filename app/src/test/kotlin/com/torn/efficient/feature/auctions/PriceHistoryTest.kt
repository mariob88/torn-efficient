package com.torn.efficient.feature.auctions

import com.torn.efficient.core.model.AuctionListing
import com.torn.efficient.core.model.AuctionPage
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure price-history tests (plan §7, Phase 2): summary math and the capped
 * multi-page window loader. No Android, no network.
 */
class PriceHistoryTest {

    private fun sale(id: Long, price: Long) = AuctionListing(
        id = id,
        seller = null,
        buyer = null,
        timestamp = 1_700_000_000L + id,
        price = price,
        bids = 1,
        item = null,
    )

    // --- summarizePrices ---

    @Test
    fun `summary is null for empty history`() {
        assertNull(summarizePrices(emptyList()))
    }

    @Test
    fun `summary reports count, lowest, highest and rounded average`() {
        val summary = summarizePrices(listOf(sale(1, 100), sale(2, 200), sale(3, 201)))!!
        assertEquals(3, summary.count)
        assertEquals(100L, summary.lowest)
        assertEquals(201L, summary.highest)
        assertEquals(167L, summary.average) // 501 / 3 = 167
    }

    @Test
    fun `summary handles billion-TC prices without overflow`() {
        val summary = summarizePrices(listOf(sale(1, 8_330_869_620), sale(2, 1_000_000_001)))!!
        assertEquals(1_000_000_001L, summary.lowest)
        assertEquals(8_330_869_620L, summary.highest)
        assertEquals(4_665_434_811L, summary.average)
    }

    // --- loadPriceHistoryWindow ---

    @Test
    fun `single page without cursor reports no older sales`() = runTest {
        val calls = mutableListOf<String?>()
        val window = loadPriceHistoryWindow(maxPages = 2) { cursor ->
            calls += cursor
            AuctionPage(listings = listOf(sale(1, 10), sale(2, 20)), nextCursor = null)
        }
        assertEquals(listOf<String?>(null), calls)
        assertEquals(listOf(1L, 2L), window.listings.map { it.id })
        assertFalse(window.hasOlderSales)
    }

    @Test
    fun `pages are merged and boundary listings deduplicated`() = runTest {
        val pages = ArrayDeque(
            listOf(
                AuctionPage(listings = listOf(sale(1, 10), sale(2, 20)), nextCursor = "cursor-2"),
                AuctionPage(listings = listOf(sale(2, 20), sale(3, 30)), nextCursor = null),
            ),
        )
        val cursors = mutableListOf<String?>()
        val window = loadPriceHistoryWindow(maxPages = 2) { cursor ->
            cursors += cursor
            pages.removeFirst()
        }
        assertEquals(listOf<String?>(null, "cursor-2"), cursors)
        assertEquals(listOf(1L, 2L, 3L), window.listings.map { it.id })
        assertFalse(window.hasOlderSales)
    }

    @Test
    fun `page cap stops fetching and flags older sales`() = runTest {
        var calls = 0
        val window = loadPriceHistoryWindow(maxPages = 2) {
            calls++
            AuctionPage(listings = listOf(sale(calls.toLong(), calls * 100L)), nextCursor = "cursor-$calls")
        }
        assertEquals(2, calls)
        assertEquals(listOf(1L, 2L), window.listings.map { it.id })
        assertTrue(window.hasOlderSales)
    }

    @Test
    fun `empty page stops paging`() = runTest {
        var calls = 0
        val window = loadPriceHistoryWindow(maxPages = 2) {
            calls++
            if (calls == 1) {
                AuctionPage(listings = emptyList(), nextCursor = "cursor-2")
            } else {
                AuctionPage(listings = listOf(sale(9, 90)), nextCursor = null)
            }
        }
        assertEquals(1, calls)
        assertTrue(window.listings.isEmpty())
        assertFalse(window.hasOlderSales)
    }
}
