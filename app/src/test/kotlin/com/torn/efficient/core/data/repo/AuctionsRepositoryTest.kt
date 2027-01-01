package com.torn.efficient.core.data.repo

import com.torn.efficient.core.api.AccessLevelException
import com.torn.efficient.core.api.InvalidKeyException
import com.torn.efficient.core.api.TornJson
import com.torn.efficient.core.model.AuctionCategory
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuctionsRepositoryTest {

    private fun mockClient(body: String) =
        HttpClient(MockEngine) {
            install(ContentNegotiation) { json(TornJson) }
            expectSuccess = false
            engine {
                addHandler { req ->
                    respond(
                        content = body,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            }
        }

    private fun newRepository(key: String = "test-key"): AuctionsRepository {
        val client = mockClient("{}")
        return AuctionsRepository.create({ key }, { client })
    }

    // --- create() factory ---

    @Test
    fun `create returns a non-null AuctionsRepository`() = runTest {
        val client = mockClient("{}")
        val repo = AuctionsRepository.create({ "k" }, { client })
        assertNotNull(repo)
    }

    // --- Delegate correctness (integration-style) ---

    @Test
    fun `ongoing listings decode with seller and nullable buyer`() = runTest {
        val json = """
            {
              "auctionhouse": [
                {"id": 1, "seller": {"id": 10, "name": "Alice"}, "buyer": null,
                 "timestamp": 1700000000, "price": 500000, "bids": 0,
                 "item": {"id": 163, "name": "Energy Drink", "type": "Energy Drink"}},
                {"id": 2, "seller": {"id": 11, "name": "Bob"}, "buyer": {"id": 12, "name": "Carol"},
                 "timestamp": 1700000100, "price": 2500000, "bids": 7,
                 "item": {"id": 14, "uid": 99, "name": "Unique", "type": "Weapon", "rarity": "orange", "bonuses": []}}
              ],
              "auctionhouse_timestamp": 1700000000,
              "auctionhouse_delay": 900
            }
        """.trimIndent()
        val repo = AuctionsRepository.create({ "k" }, { mockClient(json) })
        val page = repo.getAuctionHouse(AuctionCategory.ONGOING)
        assertEquals(2, page.listings.size)
        assertEquals(1L, page.listings[0].id)
        assertNull(page.listings[0].buyer)
        assertEquals("Carol", page.listings[1].buyer?.name)
        assertEquals(900, page.delaySeconds)
    }

    @Test
    fun `next cursor is extracted from metadata links`() = runTest {
        val json = """
            {
              "auctionhouse": [],
              "_metadata": {
                "links": {
                  "prev": null,
                  "next": "https://api.torn.com/v2/market/auctionhouse?&limit=50&cat=ongoing&sort=asc&from=1700000999"
                }
              }
            }
        """.trimIndent()
        val repo = AuctionsRepository.create({ "k" }, { mockClient(json) })
        val page = repo.getAuctionHouse(AuctionCategory.ONGOING)
        assertEquals("1700000999", page.nextCursor)
    }

    @Test
    fun `complete pages back through the to cursor on prev`() = runTest {
        val json = """
            {
              "auctionhouse": [],
              "_metadata": {
                "links": {
                  "prev": "https://api.torn.com/v2/market/auctionhouse?&limit=50&sort=desc&to=1700000999",
                  "next": null
                }
              }
            }
        """.trimIndent()
        val repo = AuctionsRepository.create({ "k" }, { mockClient(json) })
        val page = repo.getAuctionHouse(AuctionCategory.COMPLETE)
        assertEquals("1700000999", page.nextCursor)
    }

    @Test
    fun `missing metadata means no more pages`() = runTest {
        val repo = AuctionsRepository.create({ "k" }, { mockClient("""{"auctionhouse": []}""") })
        val page = repo.getAuctionHouse(AuctionCategory.COMPLETE)
        assertNull(page.nextCursor)
        assertTrue(page.listings.isEmpty())
    }

    // --- Parameter passing ---

    @Test
    fun `request carries cat, limit, comment and the cursor param`() = runTest {
        val urlCaptor = mutableListOf<String>()
        val client = HttpClient(MockEngine) {
            install(ContentNegotiation) { json(TornJson) }
            expectSuccess = false
            engine {
                addHandler { req ->
                    urlCaptor.add(req.url.toString())
                    respond("""{"auctionhouse": []}""", headers = headersOf(HttpHeaders.ContentType, "application/json"))
                }
            }
        }
        val repo = AuctionsRepository.create({ "k" }, { client })
        repo.getAuctionHouse(AuctionCategory.ONGOING, limit = 25, cursor = "1700000000")
        val url = urlCaptor.single()
        assertTrue(url.contains("cat=ongoing"))
        assertTrue(url.contains("limit=25"))
        assertTrue(url.contains("comment=torn-efficient"))
        assertTrue(url.contains("from=1700000000"))

        urlCaptor.clear()
        repo.getAuctionHouse(AuctionCategory.COMPLETE, cursor = "1700000000")
        assertTrue(urlCaptor.single().contains("to=1700000000"))
    }

    @Test
    fun `limit is clamped to the Torn maximum`() = runTest {
        val urlCaptor = mutableListOf<String>()
        val client = HttpClient(MockEngine) {
            install(ContentNegotiation) { json(TornJson) }
            expectSuccess = false
            engine {
                addHandler { req ->
                    urlCaptor.add(req.url.toString())
                    respond("""{"auctionhouse": []}""", headers = headersOf(HttpHeaders.ContentType, "application/json"))
                }
            }
        }
        val repo = AuctionsRepository.create({ "k" }, { client })
        repo.getAuctionHouse(AuctionCategory.COMPLETE, limit = 5_000)
        assertTrue(urlCaptor.single().contains("limit=100"))
    }

    @Test
    fun `item history request targets the item path and pages via to cursor`() = runTest {
        val urlCaptor = mutableListOf<String>()
        val client = HttpClient(MockEngine) {
            install(ContentNegotiation) { json(TornJson) }
            expectSuccess = false
            engine {
                addHandler { req ->
                    urlCaptor.add(req.url.toString())
                    respond(
                        """{"auctionhouse": [], "_metadata": {"links": {"prev": "https://api.torn.com/v2/market/483/auctionhouse?&limit=100&sort=desc&to=1700000999", "next": null}}}""",
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            }
        }
        val repo = AuctionsRepository.create({ "k" }, { client })
        val page = repo.getItemAuctionHistory(itemId = 483, limit = 25, cursor = "1700000000")
        assertEquals("1700000999", page.nextCursor)
        val url = urlCaptor.single()
        assertTrue(url.contains("market/483/auctionhouse"))
        assertTrue(url.contains("cat=complete"))
        assertTrue(url.contains("limit=25"))
        assertTrue(url.contains("comment=torn-efficient"))
        assertTrue(url.contains("to=1700000000"))
    }

    @Test
    fun `my listings request targets the user path with explicit sort and cursor`() = runTest {
        val urlCaptor = mutableListOf<String>()
        val client = HttpClient(MockEngine) {
            install(ContentNegotiation) { json(TornJson) }
            expectSuccess = false
            engine {
                addHandler { req ->
                    urlCaptor.add(req.url.toString())
                    val links = if (req.url.parameters["cat"] == "complete") {
                        """{"prev": "https://api.torn.com/v2/user/auctionhouse?&limit=20&cat=complete&sort=DESC&to=1700000777", "next": null}"""
                    } else {
                        """{"prev": null, "next": "https://api.torn.com/v2/user/auctionhouse?&limit=20&cat=ongoing&sort=ASC&from=1700000888"}"""
                    }
                    respond(
                        """{"auctionhouse": [], "_metadata": {"links": $links}}""",
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            }
        }
        val repo = AuctionsRepository.create({ "k" }, { client })

        val ongoing = repo.getMyAuctionHouse(AuctionCategory.ONGOING, limit = 20)
        assertEquals("1700000888", ongoing.nextCursor)
        val ongoingUrl = urlCaptor.single()
        assertTrue(ongoingUrl.contains("user/auctionhouse"))
        assertTrue(ongoingUrl.contains("cat=ongoing"))
        assertTrue(ongoingUrl.contains("sort=ASC"))
        assertTrue(ongoingUrl.contains("comment=torn-efficient"))
        assertEquals(null, ongoing.delaySeconds)

        urlCaptor.clear()
        val complete = repo.getMyAuctionHouse(AuctionCategory.COMPLETE, limit = 20, cursor = "1700000000")
        assertEquals("1700000777", complete.nextCursor)
        val completeUrl = urlCaptor.single()
        assertTrue(completeUrl.contains("user/auctionhouse"))
        assertTrue(completeUrl.contains("cat=complete"))
        assertTrue(completeUrl.contains("sort=DESC"))
        assertTrue(completeUrl.contains("to=1700000000"))
    }

    @Test
    fun `my listings decode without a seller`() = runTest {
        val json = """
            {
              "auctionhouse": [
                {"id": 7, "buyer": null, "timestamp": 1700000000, "price": 12345678901, "bids": 3,
                 "item": {"id": 163, "name": "Energy Drink", "type": "Energy Drink"}}
              ]
            }
        """.trimIndent()
        val repo = AuctionsRepository.create({ "k" }, { mockClient(json) })
        val page = repo.getMyAuctionHouse(AuctionCategory.ONGOING)
        assertEquals(1, page.listings.size)
        assertNull(page.listings[0].seller)
        assertEquals(12345678901L, page.listings[0].price)
        assertEquals("Energy Drink", page.listings[0].item?.name)
    }

    // --- Error propagation ---

    @Test
    fun `errors from the API propagate through the repository`() = runTest {
        val repo = AuctionsRepository.create({ "k" }, { mockClient("""{"error": {"code": 2, "error": "Bad key"}}""") })
        val result = runCatching { repo.getAuctionHouse(AuctionCategory.ONGOING) }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is InvalidKeyException)
    }

    @Test
    fun `my listings access-level error maps to AccessLevelException`() = runTest {
        val repo = AuctionsRepository.create(
            { "k" },
            { mockClient("""{"error": {"code": 16, "error": "Access level of this key is not high enough"}}""") },
        )
        val result = runCatching { repo.getMyAuctionHouse(AuctionCategory.ONGOING) }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is AccessLevelException)
    }
}