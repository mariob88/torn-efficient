package com.torn.efficient.core.api

import com.torn.efficient.core.api.model.ForumCategoriesResponse
import com.torn.efficient.core.api.model.ForumAuthorDto
import com.torn.efficient.core.api.model.ForumCategoryDto
import com.torn.efficient.core.api.model.ForumFeedEntryDto
import com.torn.efficient.core.api.model.ForumFeedResponse
import com.torn.efficient.core.api.model.ForumPollAnswerDto
import com.torn.efficient.core.api.model.ForumPollDto
import com.torn.efficient.core.api.model.ForumPostDto
import com.torn.efficient.core.api.model.ForumPostsResponse
import com.torn.efficient.core.api.model.ForumSubscribedThreadDto
import com.torn.efficient.core.api.model.ForumSubscribedThreadsResponse
import com.torn.efficient.core.api.model.ForumThreadDto
import com.torn.efficient.core.api.model.ForumThreadExtendedDto
import com.torn.efficient.core.api.model.ForumThreadResponse
import com.torn.efficient.core.api.model.ForumThreadsResponse
import com.torn.efficient.core.api.model.ForumUserPostsResponse
import com.torn.efficient.core.api.model.ForumUserThreadsResponse
import com.torn.efficient.core.model.ForumAuthor
import com.torn.efficient.core.api.ForumBatchResult
import com.torn.efficient.core.model.ForumCategory
import com.torn.efficient.core.model.ForumFeedEntry
import com.torn.efficient.core.model.ForumPost
import com.torn.efficient.core.model.ForumPoll
import com.torn.efficient.core.model.ForumPollAnswer
import com.torn.efficient.core.model.ForumSubscribedThread
import com.torn.efficient.core.model.ForumThread
import com.torn.efficient.core.model.ForumThreadExtended
import kotlinx.serialization.Serializable

/**
 * Torn API **v2** forum client — read-only.
 *
 * Every call goes through [TornRequester], which routes it through the shared
 * [RateGovernor]. This class assigns the priority class and coalescing key per
 * call site; it is otherwise a pure HTTP→DTO mapper.
 */
class ForumApiV2(
    private val requester: TornRequester,
) : ForumApi {

    override suspend fun getCategories(): List<ForumCategory> {
        val json = requester.request(
            "forum/categories",
            mapOf("comment" to "torn-efficient"),
            priority = ApiPriority.USER,
            coalesceKey = "forum:categories",
        )
        val dto = TornJson.decodeFromString<ForumCategoriesResponse>(json)
        return dto.categories.orEmpty().map { it.toDomain() }
    }

    override suspend fun getLatestThreads(
        limit: Int,
        cursor: Long?,
    ): List<ForumThread> = getThreads(
        endpoint = "forum/threads",
        cursor = cursor,
        limit = limit,
        priority = ApiPriority.BACKGROUND,
        coalesceKey = "forum:latest:$cursor",
    )

    private suspend fun getThreads(
        endpoint: String,
        cursor: Long?,
        limit: Int,
        priority: ApiPriority,
        coalesceKey: String?,
    ): List<ForumThread> {
        val params = buildMap {
            put("limit", limit.coerceIn(1, 100).toString())
            put("comment", "torn-efficient")
            if (cursor != null) put("to", cursor.toString())
        }
        val json = requester.request(endpoint, params, priority, coalesceKey)
        val dto = TornJson.decodeFromString<ForumThreadsResponse>(json)
        return dto.threads.orEmpty().map { it.toDomain() }
    }

    override suspend fun getCategoryThreads(
        categoryIds: String,
        limit: Int,
        cursor: Long?,
    ): List<ForumThread> {
        val params = buildMap {
            put("limit", limit.coerceIn(1, 100).toString())
            put("comment", "torn-efficient")
            if (cursor != null) put("to", cursor.toString())
        }
        val json = requester.request(
            "forum/$categoryIds/threads",
            params,
            priority = ApiPriority.USER,
            coalesceKey = "forum:category:$categoryIds:$cursor",
        )
        val dto = TornJson.decodeFromString<ForumThreadsResponse>(json)
        return dto.threads.orEmpty().map { it.toDomain() }
    }

    override suspend fun getThread(
        threadId: Long,
        stripTags: Boolean,
    ): ForumThreadExtended {
        val params = buildMap {
            put("comment", "torn-efficient")
            put("stripTags", stripTags.toString())
        }
        val json = requester.request(
            "forum/$threadId/thread",
            params,
            priority = ApiPriority.USER,
            coalesceKey = "forum:thread:$threadId",
        )
        val dto = TornJson.decodeFromString<ForumThreadResponse>(json)
        return dto.thread?.toDomain()
            ?: throw ApiResponseException(0, "Thread $threadId not found")
    }

    override suspend fun getPosts(
        threadId: Long,
        offset: Int,
        limit: Int,
        stripTags: Boolean,
    ): List<ForumPost> {
        val params = buildMap {
            put("id", threadId.toString())
            put("offset", offset.toString())
            put("limit", limit.coerceIn(1, 20).toString())
            put("comment", "torn-efficient")
            put("stripTags", stripTags.toString())
        }
        val json = requester.request(
            "forum/posts",
            params,
            priority = ApiPriority.USER,
            coalesceKey = "forum:posts:$threadId:$offset",
        )
        val dto = TornJson.decodeFromString<ForumPostsResponse>(json)
        return dto.posts.orEmpty().map { it.toDomain() }
    }

    override suspend fun getThreadWithPosts(
        threadId: Long,
        offset: Int,
        limit: Int,
        stripTags: Boolean,
    ): ForumBatchResult {
        val params = buildMap {
            put("selections", "thread,posts")
            put("id", threadId.toString())
            put("offset", offset.toString())
            put("limit", limit.coerceIn(1, 20).toString())
            put("comment", "torn-efficient")
            put("stripTags", stripTags.toString())
        }
        val json = requester.request(
            "forum",
            params,
            priority = ApiPriority.USER,
            coalesceKey = "forum:thread:$threadId:$offset",
        )
        // The batch response contains both `thread` and `posts` keys.
        val threadDto = TornJson.decodeFromString<BatchThreadDto>(json)
        val thread = threadDto.thread?.toDomain()
        val posts = threadDto.posts.orEmpty().map { it.toDomain() }
        return ForumBatchResult(thread, posts)
    }

    override suspend fun getSubscribedThreads(): List<ForumSubscribedThread> {
        val json = requester.request(
            "user",
            mapOf("selections" to "forumsubscribedthreads", "comment" to "torn-efficient"),
            priority = ApiPriority.BACKGROUND,
            coalesceKey = "forum:subscribed",
        )
        val dto = TornJson.decodeFromString<ForumSubscribedThreadsResponse>(json)
        return dto.forumSubscribedThreads.orEmpty().map { it.toDomain() }
    }

    override suspend fun getForumFeed(limit: Int): List<ForumFeedEntry> {
        val json = requester.request(
            "user",
            mapOf(
                "selections" to "forumfeed",
                "limit" to limit.toString(),
                "comment" to "torn-efficient",
            ),
            priority = ApiPriority.BACKGROUND,
            coalesceKey = "forum:feed:$limit",
        )
        val dto = TornJson.decodeFromString<ForumFeedResponse>(json)
        return dto.forumFeed.orEmpty().map { it.toDomain() }
    }

    override suspend fun getUserThreads(limit: Int): List<ForumThread> {
        val json = requester.request(
            "user",
            mapOf(
                "selections" to "forumthreads",
                "limit" to limit.coerceIn(1, 100).toString(),
                "comment" to "torn-efficient",
            ),
            priority = ApiPriority.BACKGROUND,
            coalesceKey = "forum:mythreads:$limit",
        )
        val dto = TornJson.decodeFromString<ForumUserThreadsResponse>(json)
        return dto.forumThreads.orEmpty().map { it.toDomain() }
    }

    override suspend fun getUserPosts(
        limit: Int,
        to: Long?,
    ): List<ForumPost> {
        val params = buildMap {
            put("selections", "forumposts")
            put("limit", limit.coerceIn(1, 20).toString())
            put("comment", "torn-efficient")
            put("stripTags", "true")
            if (to != null) put("to", to.toString())
        }
        val json = requester.request(
            "user",
            params,
            priority = ApiPriority.BACKGROUND,
            coalesceKey = "forum:myposts:$limit:$to",
        )
        val dto = TornJson.decodeFromString<ForumUserPostsResponse>(json)
        return dto.forumPosts.orEmpty().map { it.toDomain() }
    }

    // --- DTO → domain mappers (inline) ------------------------------------

    private fun ForumCategoryDto.toDomain(): ForumCategory = ForumCategory(
        id = id ?: 0,
        title = title ?: "Unknown",
        acronym = acronym,
        threadCount = threads,
    )

    private fun ForumThreadDto.toDomain(): ForumThread = ForumThread(
        id = id ?: 0L,
        title = title ?: "",
        forumId = forum_id ?: 0,
        replyCount = posts,
        rating = rating,
        viewCount = views,
        author = author?.toDomain(),
        lastPoster = last_poster?.toDomain(),
        firstPostTime = first_post_time,
        lastPostTime = last_post_time,
        hasPoll = has_poll,
        isLocked = is_locked,
        isSticky = is_sticky,
    )

    private fun ForumThreadExtendedDto.toDomain(): ForumThreadExtended = ForumThreadExtended(
        id = id ?: 0L,
        title = title ?: "",
        forumId = forum_id ?: 0,
        replyCount = posts,
        rating = rating,
        viewCount = views,
        author = author?.toDomain(),
        lastPoster = last_poster?.toDomain(),
        firstPostTime = first_post_time,
        lastPostTime = last_post_time,
        hasPoll = has_poll,
        isLocked = is_locked,
        isSticky = is_sticky,
        content = content,
        contentHtml = content_raw,
        poll = poll?.toDomain(),
    )

    private fun ForumPostDto.toDomain(): ForumPost = ForumPost(
        id = id ?: 0L,
        threadId = thread_id ?: 0L,
        author = author?.toDomain(),
        isLegacy = is_legacy,
        isTopic = is_topic,
        isEdited = is_edited,
        isPinned = is_pinned,
        createdTime = created_time,
        editedBy = edited_by,
        hasQuote = has_quote,
        quotedPostId = quoted_post_id,
        content = content,
        likes = likes,
        dislikes = dislikes,
    )

    private fun ForumAuthorDto.toDomain(): ForumAuthor = ForumAuthor(
        id = id,
        username = username,
        karma = karma,
    )

    private fun ForumPollDto.toDomain(): ForumPoll = ForumPoll(
        question = question,
        answerCount = answers_count,
        answers = answers.orEmpty().map { it.toDomain() },
    )

    private fun ForumPollAnswerDto.toDomain(): ForumPollAnswer = ForumPollAnswer(
        text = answer,
        votes = votes,
    )

    private fun ForumSubscribedThreadDto.toDomain(): ForumSubscribedThread = ForumSubscribedThread(
        id = id ?: 0L,
        title = title ?: "",
        forumId = forum_id ?: 0,
        replyCount = posts,
        lastPostTime = last_post_time,
    )

    private fun ForumFeedEntryDto.toDomain(): ForumFeedEntry = ForumFeedEntry(
        id = id,
        type = type,
        threadId = thread_id,
        postId = post_id,
        creator = creator?.toDomain(),
        createdTime = created_time,
        content = content,
    )

    /**
     * Batch response shape for `selections=thread,posts&id=...`.
     * This is a lightweight wrapper to deserialize the combined JSON.
     */
    @Serializable
    private data class BatchThreadDto(
        val thread: ForumThreadExtendedDto? = null,
        val posts: List<ForumPostDto> = emptyList(),
    )
}
