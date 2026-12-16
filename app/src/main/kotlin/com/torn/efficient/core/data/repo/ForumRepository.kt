package com.torn.efficient.core.data.repo

import com.torn.efficient.core.api.ForumApi
import com.torn.efficient.core.api.ForumApiV2
import com.torn.efficient.core.api.RateGovernor
import com.torn.efficient.core.api.TornRequester
import com.torn.efficient.core.model.ForumCategory
import com.torn.efficient.core.model.ForumFeedEntry
import com.torn.efficient.core.model.ForumPost
import com.torn.efficient.core.model.ForumSubscribedThread
import com.torn.efficient.core.model.ForumThread
import com.torn.efficient.core.model.ForumThreadExtended

/**
 * Forum repository — the single access point for all forum data.
 *
 * Delegates directly to [ForumApi]; nothing is cached locally (lists are
 * rebuilt from the API each time a screen opens). All requests are paced by
 * the shared [com.torn.efficient.core.api.RateGovernor] through
 * [com.torn.efficient.core.api.TornRequester].
 */
class ForumRepository(
    private val forumApi: ForumApi,
) {

    /** List all forum categories (static list, re-fetched per screen open). */
    suspend fun getCategories(): List<ForumCategory> = forumApi.getCategories()

    /**
     * List the latest threads (global, across all categories).
     * @param limit max 100 (default 25).
     * @param cursor optional cursor (`first_post_time` of last item).
     */
    suspend fun getLatestThreads(limit: Int = 25, cursor: Long? = null): List<ForumThread> =
        forumApi.getLatestThreads(limit, cursor)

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
    ): List<ForumThread> = forumApi.getCategoryThreads(categoryIds, limit, cursor)

    /**
     * Read a single thread with full content (topic post).
     * @param threadId the thread ID.
     * @param stripTags false to get HTML content.
     */
    suspend fun getThread(threadId: Long, stripTags: Boolean = false): ForumThreadExtended =
        forumApi.getThread(threadId, stripTags)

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
    ): List<ForumPost> = forumApi.getPosts(threadId, offset, limit, stripTags)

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
    ) = forumApi.getThreadWithPosts(threadId, offset, limit, stripTags)

    /**
     * List threads the user has subscribed to (Following tab).
     * Requires Minimal key or higher.
     */
    suspend fun getSubscribedThreads(): List<ForumSubscribedThread> =
        forumApi.getSubscribedThreads()

    /**
     * Read the user's forum feed (Activity tab).
     * Requires Minimal key or higher.
     */
    suspend fun getForumFeed(limit: Int = 50): List<ForumFeedEntry> =
        forumApi.getForumFeed(limit)

    /**
     * List threads started by the user (Activity tab).
     * @param limit max 100.
     */
    suspend fun getUserThreads(limit: Int = 100): List<ForumThread> =
        forumApi.getUserThreads(limit)

    /**
     * List posts by the user (Activity tab).
     * @param limit max 20.
     * @param to cursor (created_time of last item).
     */
    suspend fun getUserPosts(limit: Int = 20, to: Long? = null): List<ForumPost> =
        forumApi.getUserPosts(limit, to)

    companion object {
        /**
         * Factory for creating a ForumRepository with the correct dependencies.
         * Called from [com.torn.efficient.core.di.ServiceContainer].
         */
        /**
         * @param governor shared rate governor; production passes the container's
         *   instance, tests may omit it (null = ungoverned mock transport).
         */
        fun create(
            keyProvider: suspend () -> String?,
            defaultClient: () -> io.ktor.client.HttpClient,
            governor: RateGovernor? = null,
        ): ForumRepository {
            val requester = TornRequester(keyProvider, defaultClient(), governor)
            val forumApi = ForumApiV2(requester)
            return ForumRepository(forumApi)
        }
    }
}
