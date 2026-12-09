package com.torn.efficient.core.api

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
class ForumApiV2Test {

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

    // --- Categories ---

    @Test
    fun `getCategories decodes category list`() = runTest {
        val json = """
            {"categories": [
              {"id": 1, "title": "General", "acronym": "GEN", "threads": 42},
              {"id": 2, "title": "Trade", "acronym": "TRD", "threads": 10}
            ]}
        """.trimIndent()
        val requester = TornRequester({ "k" }, mockClient(json))
        val api = ForumApiV2(requester)
        val categories = api.getCategories()
        assertEquals(2, categories.size)
        assertEquals(1, categories[0].id)
        assertEquals("General", categories[0].title)
        assertEquals("GEN", categories[0].acronym)
        assertEquals(42, categories[0].threadCount)
    }

    @Test
    fun `getCategories returns empty list when categories absent`() = runTest {
        val json = "{}"
        val requester = TornRequester({ "k" }, mockClient(json))
        val api = ForumApiV2(requester)
        assertTrue(api.getCategories().isEmpty())
    }

    // --- Latest threads ---

    @Test
    fun `getLatestThreads decodes thread list`() = runTest {
        val json = """
            {"threads": [
              {
                "id": 100,
                "title": "Thread One",
                "forum_id": 5,
                "posts": 10,
                "rating": 50,
                "views": 1000,
                "author": {"id": 1, "username": "alice", "karma": 100},
                "last_poster": {"id": 2, "username": "bob", "karma": 200},
                "first_post_time": 1700000000,
                "last_post_time": 1700000100,
                "has_poll": false,
                "is_locked": false,
                "is_sticky": true
              }
            ]}
        """.trimIndent()
        val requester = TornRequester({ "k" }, mockClient(json))
        val api = ForumApiV2(requester)
        val threads = api.getLatestThreads(25)
        assertEquals(1, threads.size)
        assertEquals(100L, threads[0].id)
        assertEquals("Thread One", threads[0].title)
        assertEquals(5, threads[0].forumId)
        assertEquals(10, threads[0].replyCount)
        assertEquals(50, threads[0].rating)
        assertEquals(1000L, threads[0].viewCount)
        assertEquals(1L, threads[0].author?.id)
        assertEquals("alice", threads[0].author?.username)
        assertEquals(1700000000L, threads[0].firstPostTime)
        assertEquals(true, threads[0].isSticky)
    }

    // --- Category threads ---

    @Test
    fun `getCategoryThreads builds correct endpoint`() = runTest {
        val json = """{"threads": []}"""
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
        val requester = TornRequester({ "k" }, client)
        val api = ForumApiV2(requester)
        api.getCategoryThreads("1,2", 10, null)
        val url = urlCaptor.single()
        assertTrue("endpoint should contain category path", url.contains("forum/1,2/threads") || url.contains("forum/1%2C2/threads"))
        assertTrue("should contain limit", url.contains("limit=10"))
    }

    // --- Thread ---

    @Test
    fun `getThread decodes extended thread with poll`() = runTest {
        val json = """
            {
              "thread": {
                "id": 200,
                "title": "Poll thread",
                "forum_id": 3,
                "posts": 5,
                "rating": 30,
                "views": 500,
                "author": {"id": 10, "username": "pollster", "karma": 300},
                "last_poster": {"id": 11, "username": "voter", "karma": 150},
                "first_post_time": 1700000200,
                "last_post_time": 1700000300,
                "has_poll": true,
                "is_locked": false,
                "is_sticky": false,
                "content": "Vote here!",
                "content_raw": "<p>Vote here!</p>",
                "poll": {
                  "question": "Best color?",
                  "answers_count": 2,
                  "answers": [
                    {"answer": "Red", "votes": 7},
                    {"answer": "Blue", "votes": 3}
                  ]
                }
              }
            }
        """.trimIndent()
        val requester = TornRequester({ "k" }, mockClient(json))
        val api = ForumApiV2(requester)
        val thread = api.getThread(200)
        assertEquals(200L, thread.id)
        assertEquals("Poll thread", thread.title)
        assertEquals("Vote here!", thread.content)
        assertEquals("<p>Vote here!</p>", thread.contentHtml)
        assertEquals(true, thread.hasPoll)
        assertEquals("Best color?", thread.poll?.question)
        assertEquals(2, thread.poll?.answerCount)
        assertEquals(7, thread.poll?.answers?.get(0)?.votes)
        assertEquals("Red", thread.poll?.answers?.get(0)?.text)
    }

    @Test
    fun `getThread throws when thread not found`() = runTest {
        val json = """{"thread": null}"""
        val requester = TornRequester({ "k" }, mockClient(json))
        val api = ForumApiV2(requester)
        val result = runCatching { api.getThread(999) }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ApiResponseException)
    }

    // --- Posts ---

    @Test
    fun `getPosts decodes post list`() = runTest {
        val json = """
            {"posts": [
              {
                "id": 1001,
                "thread_id": 200,
                "author": {"id": 10, "username": "alice", "karma": 100},
                "is_legacy": false,
                "is_topic": false,
                "is_edited": true,
                "is_pinned": false,
                "created_time": 1700000100,
                "edited_by": 10,
                "has_quote": false,
                "quoted_post_id": null,
                "content": "Nice thread",
                "likes": 5,
                "dislikes": 0
              }
            ]}
        """.trimIndent()
        val requester = TornRequester({ "k" }, mockClient(json))
        val api = ForumApiV2(requester)
        val posts = api.getPosts(200, 0, 20)
        assertEquals(1, posts.size)
        assertEquals(1001L, posts[0].id)
        assertEquals(200L, posts[0].threadId)
        assertEquals("alice", posts[0].author?.username)
        assertEquals(true, posts[0].isEdited)
        assertEquals(5, posts[0].likes)
    }

    // --- Batch thread+posts ---

    @Test
    fun `getThreadWithPosts decodes batch response`() = runTest {
        val json = """
            {
              "thread": {
                "id": 300,
                "title": "Batch thread",
                "forum_id": 1,
                "posts": 3,
                "rating": 20,
                "views": 200,
                "author": {"id": 20, "username": "batchuser", "karma": 50},
                "last_poster": {"id": 21, "username": "reader", "karma": 30},
                "first_post_time": 1700000300,
                "last_post_time": 1700000400,
                "has_poll": false,
                "is_locked": false,
                "is_sticky": false,
                "content": "Batch content",
                "content_raw": "<p>Batch content</p>",
                "poll": null
              },
              "posts": [
                {
                  "id": 3001,
                  "thread_id": 300,
                  "author": {"id": 20, "username": "batchuser", "karma": 50},
                  "is_legacy": false,
                  "is_topic": true,
                  "is_edited": false,
                  "is_pinned": true,
                  "created_time": 1700000300,
                  "edited_by": null,
                  "has_quote": false,
                  "quoted_post_id": null,
                  "content": "Topic post",
                  "likes": 1,
                  "dislikes": 0
                },
                {
                  "id": 3002,
                  "thread_id": 300,
                  "author": {"id": 21, "username": "reader", "karma": 30},
                  "is_legacy": false,
                  "is_topic": false,
                  "is_edited": false,
                  "is_pinned": false,
                  "created_time": 1700000400,
                  "edited_by": null,
                  "has_quote": true,
                  "quoted_post_id": 3001,
                  "content": "Reply",
                  "likes": 0,
                  "dislikes": 0
                }
              ]
            }
        """.trimIndent()
        val requester = TornRequester({ "k" }, mockClient(json))
        val api = ForumApiV2(requester)
        val result = api.getThreadWithPosts(300, 0, 20)
        assertNotNull(result.thread)
        assertEquals(300L, result.thread?.id)
        assertEquals("Batch thread", result.thread?.title)
        assertEquals(2, result.posts.size)
        assertEquals(3001L, result.posts[0].id)
        assertEquals(true, result.posts[0].isTopic)
        assertEquals(true, result.posts[0].isPinned)
        assertEquals(3002L, result.posts[1].id)
        assertEquals(true, result.posts[1].hasQuote)
        assertEquals(3001L, result.posts[1].quotedPostId)
    }

    // --- Subscribed threads ---

    @Test
    fun `getSubscribedThreads decodes`() = runTest {
        val json = """
            {"forumSubscribedThreads": [
              {"id": 400, "title": "Subbed thread", "forum_id": 2, "posts": 15, "last_post_time": 1700000500}
            ]}
        """.trimIndent()
        val requester = TornRequester({ "k" }, mockClient(json))
        val api = ForumApiV2(requester)
        val threads = api.getSubscribedThreads()
        assertEquals(1, threads.size)
        assertEquals(400L, threads[0].id)
        assertEquals("Subbed thread", threads[0].title)
        assertEquals(15, threads[0].replyCount)
    }

    // --- Forum feed ---

    @Test
    fun `getForumFeed decodes feed entries`() = runTest {
        val json = """
            {"forumFeed": [
              {
                "id": 1,
                "type": "thread",
                "thread_id": 500,
                "post_id": null,
                "creator": {"id": 30, "username": "opener", "karma": 400},
                "created_time": 1700000600,
                "content": "New thread posted"
              },
              {
                "id": 2,
                "type": "post",
                "thread_id": 500,
                "post_id": 5001,
                "creator": {"id": 31, "username": "replier", "karma": 250},
                "created_time": 1700000700,
                "content": "First reply"
              }
            ]}
        """.trimIndent()
        val requester = TornRequester({ "k" }, mockClient(json))
        val api = ForumApiV2(requester)
        val feed = api.getForumFeed(50)
        assertEquals(2, feed.size)
        assertEquals("thread", feed[0].type)
        assertEquals(500L, feed[0].threadId)
        assertEquals("opener", feed[0].creator?.username)
        assertEquals("post", feed[1].type)
        assertEquals(5001L, feed[1].postId)
    }

    // --- User threads ---

    @Test
    fun `getUserThreads decodes`() = runTest {
        val json = """
            {"forumThreads": [
              {"id": 600, "title": "My thread", "forum_id": 4, "posts": 8, "rating": 40, "views": 300,
               "author": {"id": 40, "username": "me", "karma": 500},
               "last_poster": {"id": 41, "username": "other", "karma": 100},
               "first_post_time": 1700000800, "last_post_time": 1700000900,
               "has_poll": false, "is_locked": false, "is_sticky": false}
            ]}
        """.trimIndent()
        val requester = TornRequester({ "k" }, mockClient(json))
        val api = ForumApiV2(requester)
        val threads = api.getUserThreads(100)
        assertEquals(1, threads.size)
        assertEquals(600L, threads[0].id)
        assertEquals("My thread", threads[0].title)
    }

    // --- User posts ---

    @Test
    fun `getUserPosts decodes`() = runTest {
        val json = """
            {"forumPosts": [
              {
                "id": 7001, "thread_id": 600,
                "author": {"id": 40, "username": "me", "karma": 500},
                "is_legacy": false, "is_topic": false, "is_edited": false,
                "is_pinned": false, "created_time": 1700001000,
                "edited_by": null, "has_quote": false, "quoted_post_id": null,
                "content": "My post", "likes": 2, "dislikes": 1
              }
            ]}
        """.trimIndent()
        val requester = TornRequester({ "k" }, mockClient(json))
        val api = ForumApiV2(requester)
        val posts = api.getUserPosts(20)
        assertEquals(1, posts.size)
        assertEquals(7001L, posts[0].id)
        assertEquals("My post", posts[0].content)
    }

    // --- Error handling ---

    @Test
    fun `throws InvalidKeyException when no key configured`() = runTest {
        val requester = TornRequester({ null }, mockClient("{}"))
        val api = ForumApiV2(requester)
        val result = runCatching { api.getCategories() }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is InvalidKeyException)
    }

    @Test
    fun `throws AccessLevelException for API error code 16`() = runTest {
        val json = """{"error": {"code": 16, "error": "Forum search not available"}}"""
        val requester = TornRequester({ "k" }, mockClient(json))
        val api = ForumApiV2(requester)
        val result = runCatching { api.getCategories() }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is AccessLevelException)
    }

    @Test
    fun `throws ApiResponseException for API error code 9 (API disabled)`() {
        // Code 9 is "API disabled" — not a daily limit (SEC-16).
        val exc = runCatching {
            TornRequester.throwIfApiError(
                """{"error": {"code": 9, "error": "API disabled"}}""",
            )
        }.exceptionOrNull()
        assertTrue(exc is ApiResponseException)
        assertEquals(9, (exc as ApiResponseException).code)
    }

    @Test
    fun `throws ApiResponseException for unknown error code`() = runTest {
        val json = """{"error": {"code": 999, "error": "Unknown error"}}"""
        val requester = TornRequester({ "k" }, mockClient(json))
        val api = ForumApiV2(requester)
        val result = runCatching { api.getCategories() }
        assertTrue(result.isFailure)
        val exc = result.exceptionOrNull()
        assertTrue(exc is ApiResponseException)
        assertEquals(999, (exc as ApiResponseException).code)
    }

    // --- Limit coercion ---

    @Test
    fun `getPosts limits are coerced to max 20`() = runTest {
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
        val requester = TornRequester({ "k" }, client)
        val api = ForumApiV2(requester)
        api.getPosts(100, 0, 999)
        val url = urlCaptor.single()
        assertTrue(url.contains("limit=20"))
    }

    // --- ForumAuthorDto mapper (shared with other mappers) ---

    @Test
    fun `ForumAuthorDto maps nullable fields correctly`() = runTest {
        val json = """
            {"categories": [
              {"id": 1, "title": "Test", "acronym": null, "threads": null}
            ]}
        """.trimIndent()
        val requester = TornRequester({ "k" }, mockClient(json))
        val api = ForumApiV2(requester)
        val categories = api.getCategories()
        assertEquals(1, categories[0].id)
        assertEquals("Test", categories[0].title)
        assertNull(categories[0].acronym)
        assertNull(categories[0].threadCount)
    }
}
