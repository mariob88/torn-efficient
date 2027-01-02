package com.torn.efficient.core.data.mapper

import com.torn.efficient.core.api.TornJson
import com.torn.efficient.core.api.model.StockDetailResponseDto
import com.torn.efficient.core.api.model.StocksResponseDto
import com.torn.efficient.core.api.model.UserStocksResponseDto
import com.torn.efficient.core.model.AlertDirection
import com.torn.efficient.core.model.PriceAlert
import com.torn.efficient.core.model.StockRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StockMappersTest {

    @Test
    fun `stocks list decodes and maps leniently`() {
        val json = """
            {
              "stocks": [
                {
                  "id": 1,
                  "name": "Torn & Co",
                  "acronym": "TNC",
                  "images": {"logo": "https://img/logo.svg", "full": "https://img/full.svg"},
                  "market": {"price": 1157.48, "cap": 32800000000000, "shares": 1000000, "investors": 31800},
                  "bonus": {"passive": true, "frequency": 7, "requirement": 1500000, "description": "Weekly dividend"}
                },
                {"id": 0, "name": "Broken id"},
                {"name": "Missing id"}
              ]
            }
        """.trimIndent()
        val stocks = TornJson.decodeFromString<StocksResponseDto>(json).toDomain(nowMs = 1234L)

        assertEquals(1, stocks.size)
        val stock = stocks.single()
        assertEquals(1, stock.id)
        assertEquals("Torn & Co", stock.name)
        assertEquals("TNC", stock.acronym)
        assertEquals("https://img/logo.svg", stock.logoUrl)
        assertEquals("https://img/full.svg", stock.portfolioLogoUrl)
        assertEquals(1157.48, stock.price, 0.0001)
        assertEquals(32_800_000_000_000L, stock.marketCap)
        assertEquals(1_000_000L, stock.shares)
        assertEquals(31800, stock.investors)
        assertTrue(stock.bonus.passive)
        assertEquals(7, stock.bonus.frequency)
        assertEquals(1_500_000L, stock.bonus.requirement)
        assertEquals("Weekly dividend", stock.bonus.description)
        assertEquals(1234L, stock.updatedAt)
    }

    @Test
    fun `null list and blank fields degrade to safe defaults`() {
        val empty = TornJson.decodeFromString<StocksResponseDto>("{}").toDomain(1L)
        assertTrue(empty.isEmpty())

        val stock = StocksResponseDto(
            stocks = listOf(
                com.torn.efficient.core.api.model.StockDto(
                    id = 7,
                    name = " ",
                    acronym = "",
                ),
            ),
        ).toDomain(2L).single()
        assertEquals("Stock #7", stock.name)
        assertEquals("STO", stock.acronym)
        assertNull(stock.logoUrl)
        assertEquals(0.0, stock.price, 0.0)
    }

    @Test
    fun `detail maps all six performances and sorts history oldest first`() {
        val json = """
            {
              "stocks": {
                "id": 1,
                "name": "Torn & Co",
                "acronym": "TNC",
                "market": {"price": 100.0, "cap": 1000, "shares": 10, "investors": 2},
                "chart": {
                  "performance": {
                    "last_hour": {"change": 1.0, "change_percentage": 1.0, "start": 99.0, "end": 100.0, "high": 101.0, "low": 98.0},
                    "last_day": {"change": 2.0, "change_percentage": 2.0, "start": 98.0, "end": 100.0, "high": 103.0, "low": 97.0},
                    "last_week": {"change": 3.0, "change_percentage": 3.0, "start": 97.0, "end": 100.0, "high": 104.0, "low": 96.0},
                    "last_month": {"change": 4.0, "change_percentage": 4.0, "start": 96.0, "end": 100.0, "high": 105.0, "low": 95.0},
                    "last_year": {"change": 5.0, "change_percentage": 5.0, "start": 95.0, "end": 100.0, "high": 106.0, "low": 94.0},
                    "all_time": {"change": 6.0, "change_percentage": 6.0, "start": 94.0, "end": 100.0, "high": 107.0, "low": 93.0}
                  },
                  "history": [
                    {"timestamp": 300, "price": 100.0, "change": 1.0},
                    {"timestamp": 100, "price": 98.0},
                    {"timestamp": 200, "price": 99.0, "change": 0.0},
                    {"price": 50.0},
                    {"timestamp": 400}
                  ]
                }
              }
            }
        """.trimIndent()
        val detail = TornJson.decodeFromString<StockDetailResponseDto>(json).toDomain(10L)

        assertNotNull(detail)
        detail!!
        assertEquals(1, detail.stock.id)
        assertEquals(100.0, detail.stock.price, 0.0)
        assertEquals(6, detail.performances.size)
        StockRange.entries.forEach { range ->
            assertTrue("missing performance for $range", detail.performances.containsKey(range))
        }
        assertEquals(3.0, detail.performance(StockRange.WEEK)!!.change, 0.0)
        assertEquals(4.0, detail.performance(StockRange.MONTH)!!.changePercentage, 0.0)
        assertEquals(listOf(100L, 200L, 300L), detail.history.map { it.timestamp })
        assertEquals(listOf(98.0, 99.0, 100.0), detail.history.map { it.price })
        assertEquals(1.0, detail.history.last().change!!, 0.0)
    }

    @Test
    fun `detail response without stock is null`() {
        val empty = TornJson.decodeFromString<StockDetailResponseDto>("{}").toDomain(1L)
        assertNull(empty)
    }

    @Test
    fun `user stocks maps holdings transactions and bonus progress`() {
        val json = """
            {
              "stocks": [
                {
                  "id": 1,
                  "shares": 500,
                  "bonus": {"available": false, "increment": 10, "progress": 120, "frequency": 1000},
                  "transactions": [
                    {"id": 11, "shares": 200, "price": 90.0, "timestamp": 1700000000},
                    {"id": 12, "shares": 300, "price": 100.0, "timestamp": 1700000100},
                    {"id": 13, "shares": 0, "price": 100.0, "timestamp": 1700000200},
                    {"shares": 10, "price": 100.0},
                    {"id": 15, "shares": 10, "price": -1.0}
                  ]
                },
                {"id": 0, "shares": 10},
                {"id": 2, "shares": -5, "transactions": [{"shares": 5, "price": 2.0, "timestamp": 42}]}
              ]
            }
        """.trimIndent()
        val holdings = TornJson.decodeFromString<UserStocksResponseDto>(json).toDomain(99L)

        assertEquals(2, holdings.size)
        val first = holdings[0]
        assertEquals(1, first.stockId)
        assertEquals(500L, first.shares)
        assertEquals(3, first.transactions.size) // invalid rows filtered; missing id synthesized
        val synthesized = first.transactions.first { it.transactionId != 11L && it.transactionId != 12L }
        assertEquals(10L, synthesized.transactionId)
        assertEquals(100.0, synthesized.price, 0.0)
        assertEquals(10L, synthesized.shares)
        val bonus = first.bonus!!
        assertEquals(false, bonus.available)
        assertEquals(10, bonus.increment)
        assertEquals(120, bonus.progress)
        assertEquals(1000, bonus.frequency)
        assertEquals(99L, first.updatedAt)

        val second = holdings[1]
        assertEquals(2, second.stockId)
        assertEquals(0L, second.shares)
        assertEquals(1, second.transactions.size)
    }

    @Test
    fun `stock entity and domain round trip`() {
        val stock = com.torn.efficient.core.model.Stock(
            id = 4,
            name = "Name",
            acronym = "NME",
            logoUrl = "logo",
            portfolioLogoUrl = "full",
            price = 12.5,
            marketCap = 99L,
            shares = 100L,
            investors = 7,
            bonus = com.torn.efficient.core.model.StockBonus(
                passive = true,
                frequency = 3,
                requirement = 500L,
                description = "desc",
            ),
            updatedAt = 777L,
        )
        assertEquals(stock, stock.toEntity().toDomain())
    }

    @Test
    fun `price alert entity round trip`() {
        val alert = PriceAlert(
            id = 9,
            stockId = 4,
            direction = AlertDirection.BELOW,
            threshold = 12.5,
            enabled = false,
            conditionMet = true,
            lastTriggeredAt = 1000L,
            lastTriggeredPrice = 11.0,
            createdAt = 900L,
        )
        assertEquals(alert, alert.toEntity().toDomain())
    }
}
