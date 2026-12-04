package com.torn.efficient.core.data.repo

import com.torn.efficient.core.api.ForumApi
import com.torn.efficient.core.api.ForumApiV2
import com.torn.efficient.core.api.InvalidKeyException
import com.torn.efficient.core.api.TornJson
import com.torn.efficient.core.api.TornRequester
import com.torn.efficient.core.model.ForumCategory
import com.torn.efficient.core.model.ForumFeedEntry
import com.torn.efficient.core.model.ForumPost
import com.torn.efficient.core.model.ForumSubscribedThread
import com.torn.efficient.core.model.ForumThread
import com.torn.efficient.core.model.ForumThreadExtended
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
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ForumRepositoryTest {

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

    private fun newRepository(key: String = "test-key"): ForumRepository {
        val client = mockClient("{}")
        return ForumRepository.create({ key }, { client })
    }

    // --- create() factory ---

    @Test
    fun `create returns a non-null ForumRepository`() = runTest {
        val client = mockClient("{}")
        val repo = ForumRepository.create({ "k" }, { client })
        assertNotNull(repo)
    }

    // --- Delegate correctness (integration-style) ---

    @Test
    fun `getCategories delegates to ForumApi and returns categories`() = runTest {
        val json = """
            {"categories": [
              {"id": 10, "title": "Main", "acronym": "MAIN", "threads": 99}
            ]}
        """.trimIndent()
        val client = mockClient(json)
        val repo = ForumRepository.create({ "k" }, { client })
        val categories = repo.getCategories()
        assertEquals(1, categories.size)
        assertEquals(10, categories[0].id)
        assertEquals("Main", categories[0].title)
    }

    @Test
    fun `getLatestThreads delegates correctly`() = runTest {
        val json = """
            {"threads": [
              {"id": 1000, "title": "Latest", "forum_id": 1, "posts": 5, "rating": 10, "views": 50,
               "author": {"id": 1, "username": "poster", "karma": 50},
               "last_poster": {"id": 2, "username": "reply", "karma": 20},
               "first_post_time": 1700000000, "last_post_time": 1700000100,
               "has_poll": false, "is_locked": false, "is_sticky": false}
            ]}
        """.trimIndent()
        val client = mockClient(json)
        val repo = ForumRepository.create({ "k" }, { client })
        val threads = repo.getLatestThreads(25)
        assertEquals(1, threads.size)
        assertEquals(1000L, threads[0].id)
        assertEquals("Latest", threads[0].title)
    }

    @Test
    fun `getCategoryThreads delegates correctly`() = runTest {
        val json = """{"threads": [{"id": 2000, "title": "Cat thread", "forum_id": 3, "posts": 0, "rating": 0, "views": 0,
               "author": null, "last_poster": null, "first_post_time": null, "last_post_time": null,
               "has_poll": false, "is_locked": false, "is_sticky": false}]}"""
        val client = mockClient(json)
        val repo = ForumRepository.create({ "k" }, { client })
        val threads = repo.getCategoryThreads("3", 10)
        assertEquals(1, threads.size)
        assertEquals(2000L, threads[0].id)
    }

    @Test
    fun `getThread delegates correctly`() = runTest {
        val json = """
            {"thread": {
              "id": 3000, "title": "Full thread", "forum_id": 1, "posts": 2, "rating": 100, "views": 1000,
              "author": {"id": 100, "username": "creator", "karma": 1000},
              "last_poster": {"id": 101, "username": "finisher", "karma": 500},
              "first_post_time": 1700000000, "last_post_time": 1700000200,
              "has_poll": false, "is_locked": false, "is_sticky": false,
              "content": "Full content", "content_raw": "<p>Full content</p>", "poll": null
            }}
        """.trimIndent()
        val client = mockClient(json)
        val repo = ForumRepository.create({ "k" }, { client })
        val thread = repo.getThread(3000)
        assertEquals(3000L, thread.id)
        assertEquals("Full thread", thread.title)
        assertEquals("Full content", thread.content)
    }

    @Test
    fun `getPosts delegates correctly`() = runTest {
        val json = """
            {"posts": [
              {
                "id": 10001, "thread_id": 3000,
                "author": {"id": 100, "username": "creator", "karma": 1000},
                "is_legacy": false, "is_topic": true, "is_edited": false,
                "is_pinned": false, "created_time": 1700000000,
                "edited_by": null, "has_quote": false, "quoted_post_id": null,
                "content": "Topic", "likes": 10, "dislikes": 0
              }
            ]}
        """.trimIndent()
        val client = mockClient(json)
        val repo = ForumRepository.create({ "k" }, { client })
        val posts = repo.getPosts(3000, 0, 20)
        assertEquals(1, posts.size)
        assertEquals(10001L, posts[0].id)
        assertEquals("Topic", posts[0].content)
    }

    @Test
    fun `getThreadWithPosts delegates correctly`() = runTest {
        val json = """
            {
              "thread": {
                "id": 4000, "title": "Batch", "forum_id": 1, "posts": 1, "rating": 50, "views": 200,
                "author": {"id": 200, "username": "batch", "karma": 300},
                "last_poster": {"id": 200, "username": "batch", "karma": 300},
                "first_post_time": 1700000000, "last_post_time": 1700000000,
                "has_poll": false, "is_locked": false, "is_sticky": false,
                "content": "Batch", "content_raw": "<p>Batch</p>", "poll": null
              },
              "posts": [
                {
                  "id": 40001, "thread_id": 4000,
                  "author": {"id": 200, "username": "batch", "karma": 300},
                  "is_legacy": false, "is_topic": false, "is_edited": false,
                  "is_pinned": false, "created_time": 1700000100,
                  "edited_by": null, "has_quote": false, "quoted_post_id": null,
                  "content": "Reply", "likes": 0, "dislikes": 0
                }
              ]
            }
        """.trimIndent()
        val client = mockClient(json)
        val repo = ForumRepository.create({ "k" }, { client })
        val result = repo.getThreadWithPosts(4000, 0, 10)
        assertNotNull(result.thread)
        assertEquals(4000L, result.thread?.id)
        assertEquals(1, result.posts.size)
        assertEquals(40001L, result.posts[0].id)
    }

    @Test
    fun `getSubscribedThreads delegates correctly`() = runTest {
        val json = """
            {"forumSubscribedThreads": [
              {"id": 5000, "title": "Subbed", "forum_id": 2, "posts": 20, "last_post_time": 1700000500}
            ]}
        """.trimIndent()
        val client = mockClient(json)
        val repo = ForumRepository.create({ "k" }, { client })
        val threads = repo.getSubscribedThreads()
        assertEquals(1, threads.size)
        assertEquals(5000L, threads[0].id)
    }

    @Test
    fun `getForumFeed delegates correctly`() = runTest {
        val json = """
            {"forumFeed": [
              {
                "id": 1, "type": "thread", "thread_id": 6000, "post_id": null,
                "creator": {"id": 300, "username": "feeder", "karma": 100},
                "created_time": 1700000600, "content": "Feed entry"
              }
            ]}
        """.trimIndent()
        val client = mockClient(json)
        val repo = ForumRepository.create({ "k" }, { client })
        val feed = repo.getForumFeed(50)
        assertEquals(1, feed.size)
        assertEquals("thread", feed[0].type)
        assertEquals(6000L, feed[0].threadId)
    }

    @Test
    fun `getUserThreads delegates correctly`() = runTest {
        val json = """
            {"forumThreads": [
              {"id": 7000, "title": "Mine", "forum_id": 1, "posts": 3, "rating": 20, "views": 100,
               "author": {"id": 400, "username": "me", "karma": 200},
               "last_poster": {"id": 401, "username": "other", "karma": 50},
               "first_post_time": 1700000000, "last_post_time": 1700000100,
               "has_poll": false, "is_locked": false, "is_sticky": false}
            ]}
        """.trimIndent()
        val client = mockClient(json)
        val repo = ForumRepository.create({ "k" }, { client })
        val threads = repo.getUserThreads(100)
        assertEquals(1, threads.size)
        assertEquals(7000L, threads[0].id)
    }

    @Test
    fun `getUserPosts delegates correctly`() = runTest {
        val json = """
            {"forumPosts": [
              {
                "id": 80001, "thread_id": 7000,
                "author": {"id": 400, "username": "me", "karma": 200},
                "is_legacy": false, "is_topic": false, "is_edited": false,
                "is_pinned": false, "created_time": 1700000000,
                "edited_by": null, "has_quote": false, "quoted_post_id": null,
                "content": "My post", "likes": 3, "dislikes": 1
              }
            ]}
        """.trimIndent()
        val client = mockClient(json)
        val repo = ForumRepository.create({ "k" }, { client })
        val posts = repo.getUserPosts(20)
        assertEquals(1, posts.size)
        assertEquals(80001L, posts[0].id)
    }

    // --- Parameter passing ---

    @Test
    fun `getPosts passes offset and limit to API`() = runTest {
        val json = """{"posts": []}"""
        val urlCaptor = mutableListOf<String>()
        val client = HttpClient(MockEngine) {
            install(ContentNegotiation) { json(TornJson) }
            expectSuccess = false
            engine {
                addHandler { req ->
                    urlCaptor.add(req.url.toString())
                    respond(json, headers = headersOf(HttpHeaders.ContentType, "application/json"))
                }
            }
        }
        val repo = ForumRepository.create({ "k" }, { client })
        repo.getPosts(100, 5, 10)
        val url = urlCaptor.single()
        assertTrue(url.contains("id=100"))
        assertTrue(url.contains("offset=5"))
        assertTrue(url.contains("limit=10"))
    }

    @Test
    fun `getUserPosts passes limit and to cursor`() = runTest {
        val json = """{"forumPosts": []}"""
        val urlCaptor = mutableListOf<String>()
        val client = HttpClient(MockEngine) {
            install(ContentNegotiation) { json(TornJson) }
            expectSuccess = false
            engine {
                addHandler { req ->
                    urlCaptor.add(req.url.toString())
                    respond(json, headers = headersOf(HttpHeaders.ContentType, "application/json"))
                }
            }
        }
        val repo = ForumRepository.create({ "k" }, { client })
        repo.getUserPosts(15, 1700000000L)
        val url = urlCaptor.single()
        assertTrue(url.contains("selections=forumposts"))
        assertTrue(url.contains("limit=15"))
        assertTrue(url.contains("to=1700000000"))
    }

    // --- Error propagation ---

    @Test
    fun `errors from ForumApi propagate through Repository`() = runTest {
        val json = """{"error": {"code": 2, "error": "Bad key"}}"""
        val client = mockClient(json)
        val repo = ForumRepository.create({ "k" }, { client })
        val result = runCatching { repo.getCategories() }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is InvalidKeyException)
    }
}
