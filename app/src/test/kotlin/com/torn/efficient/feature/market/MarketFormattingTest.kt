package com.torn.efficient.feature.market

import com.torn.efficient.core.model.StockRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketFormattingTest {

    @Test
    fun `price formats with grouping and two decimals`() {
        assertEquals("$1,157.48", MarketFormatting.price(1157.48))
        assertEquals("$0.00", MarketFormatting.price(Double.NaN))
        assertEquals("+$4.20", MarketFormatting.signedPrice(4.2))
        assertEquals("-$4.20", MarketFormatting.signedPrice(-4.2))
        assertEquals("$0.00", MarketFormatting.signedPrice(0.0))
    }

    @Test
    fun `signed percent keeps sign and magnitude`() {
        assertEquals("+1.23%", MarketFormatting.signedPercent(1.234))
        assertEquals("-0.42%", MarketFormatting.signedPercent(-0.42))
        assertEquals("0.00%", MarketFormatting.signedPercent(0.0))
        assertEquals("0.42%", MarketFormatting.percentMagnitude(-0.42))
    }

    @Test
    fun `compact values use abbreviations`() {
        assertEquals("$32.8T", MarketFormatting.compactMoney(32_800_000_000_000L))
        assertEquals("$0", MarketFormatting.compactMoney(-5L))
        assertEquals("1,000,000", MarketFormatting.shares(1_000_000L))
        assertTrue(MarketFormatting.compactCount(31_800L).contains("31.8"))
    }

    @Test
    fun `range labels map all six ranges with default week`() {
        assertEquals(StockRange.WEEK, StockRange.DEFAULT)
        assertEquals("1H", MarketFormatting.rangeLabel(StockRange.HOUR))
        assertEquals("1D", MarketFormatting.rangeLabel(StockRange.DAY))
        assertEquals("1W", MarketFormatting.rangeLabel(StockRange.WEEK))
        assertEquals("1M", MarketFormatting.rangeLabel(StockRange.MONTH))
        assertEquals("1Y", MarketFormatting.rangeLabel(StockRange.YEAR))
        assertEquals("ALL", MarketFormatting.rangeLabel(StockRange.FULL))
    }

    @Test
    fun `updated ago handles missing timestamp`() {
        assertEquals("Not updated yet", MarketFormatting.updatedAgo(0L, 100_000L))
        assertTrue(MarketFormatting.updatedAgo(100_000L, 220_000L).startsWith("Updated "))
    }

    @Test
    fun `range parsing accepts api values`() {
        assertEquals(StockRange.WEEK, StockRange.fromApiValue("week"))
        assertEquals(StockRange.FULL, StockRange.fromApiValue("FULL"))
        assertEquals(null, StockRange.fromApiValue("decade"))
    }
}
