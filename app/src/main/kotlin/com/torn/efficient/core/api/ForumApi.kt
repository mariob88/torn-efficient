package com.torn.efficient.core.api

import com.torn.efficient.core.model.ForumCategory
import com.torn.efficient.core.model.ForumFeedEntry
import com.torn.efficient.core.model.ForumPost
import com.torn.efficient.core.model.ForumSubscribedThread
import com.torn.efficient.core.model.ForumThread
import com.torn.efficient.core.model.ForumThreadExtended

/**
 * Forum API surface — all forum reads are routed through the shared
 * [RateGovernor] by [ForumApiV2] (priority class + coalescing key per call).
 *
 * **Read-only.** No posting, replying, liking, subscribing, editing or moderation.
 */
interface ForumApi {

    /**
     * List all forum categories.
     * Cached: call once per process is sufficient (static list).
     */
    suspend fun getCategories(): List<ForumCategory>

    /**
     * List the latest threads (global, across all categories).
     * @param limit max 100 (default 25).
     * @param cursor optional cursor (`first_post_time` of last item).
     */
    suspend fun getLatestThreads(limit: Int = 25, cursor: Long? = null): List<ForumThread>

    /**
     * List threads in a specific category.
     * @param categoryIds comma-separated category IDs.
     * @param limit max 100 (default 25).
     * @param cursor optional cursor.
     */
    suspend fun getCategoryThreads(
        categoryIds: String,
        limit: Int = 25,
        cursor: Long? = null,
    ): List<ForumThread>

    /**
     * Read a single thread with full content (topic post).
     * @param threadId the thread ID.
     * @param stripTags false to get HTML content.
     */
    suspend fun getThread(threadId: Long, stripTags: Boolean = false): ForumThreadExtended

    /**
     * Read posts for a thread (older-first offset paging).
     * @param threadId the thread ID.
     * @param offset offset from the oldest post (0 = include topic post).
     * @param limit max 20.
     * @param stripTags false to get HTML content.
     */
    suspend fun getPosts(
        threadId: Long,
        offset: Int = 0,
        limit: Int = 20,
        stripTags: Boolean = false,
    ): List<ForumPost>

    /**
     * Read thread + posts in a single batch call.
     * @param threadId the thread ID.
     * @param offset offset for posts.
     * @param limit max 20.
     * @param stripTags false to get HTML content.
     */
    suspend fun getThreadWithPosts(
        threadId: Long,
        offset: Int = 0,
        limit: Int = 20,
        stripTags: Boolean = false,
    ): ForumBatchResult

    /**
     * List threads the user has subscribed to (Following tab).
     * Requires Minimal key or higher.
     */
    suspend fun getSubscribedThreads(): List<ForumSubscribedThread>

    /**
     * Read the user's forum feed (Activity tab).
     * Requires Minimal key or higher.
     */
    suspend fun getForumFeed(limit: Int = 50): List<ForumFeedEntry>

    /**
     * List threads started by the user (Activity tab).
     * @param limit max 100.
     */
    suspend fun getUserThreads(limit: Int = 100): List<ForumThread>

    /**
     * List posts by the user (Activity tab).
     * @param limit max 20.
     * @param to cursor (created_time of last item).
     */
    suspend fun getUserPosts(limit: Int = 20, to: Long? = null): List<ForumPost>
}

/**
 * Combined result from a batch thread+posts call.
 */
data class ForumBatchResult(
    val thread: ForumThreadExtended?,
    val posts: List<ForumPost>,
)
