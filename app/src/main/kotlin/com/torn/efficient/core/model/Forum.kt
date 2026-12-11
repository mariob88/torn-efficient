package com.torn.efficient.core.model

import java.util.Date

/**
 * Domain model for a forum category.
 */
data class ForumCategory(
    val id: Int,
    val title: String,
    val acronym: String?,
    val threadCount: Int?,
)

/**
 * Domain model for a forum thread (list view).
 */
data class ForumThread(
    val id: Long,
    val title: String,
    val forumId: Int,
    val replyCount: Int?,
    val rating: Int?,
    val viewCount: Long?,
    val author: ForumAuthor?,
    val lastPoster: ForumAuthor?,
    val firstPostTime: Long?,
    val lastPostTime: Long?,
    val hasPoll: Boolean?,
    val isLocked: Boolean?,
    val isSticky: Boolean?,
)

/**
 * Domain model for a forum thread (reader view — includes full content).
 */
data class ForumThreadExtended(
    val id: Long,
    val title: String,
    val forumId: Int,
    val replyCount: Int?,
    val rating: Int?,
    val viewCount: Long?,
    val author: ForumAuthor?,
    val lastPoster: ForumAuthor?,
    val firstPostTime: Long?,
    val lastPostTime: Long?,
    val hasPoll: Boolean?,
    val isLocked: Boolean?,
    val isSticky: Boolean?,
    val content: String?,           // plain text
    val contentHtml: String?,       // HTML
    val poll: ForumPoll?,
)

/**
 * Domain model for a forum post / reply.
 */
data class ForumPost(
    val id: Long,
    val threadId: Long,
    val author: ForumAuthor?,
    val isLegacy: Boolean?,
    val isTopic: Boolean?,
    val isEdited: Boolean?,
    val isPinned: Boolean?,
    val createdTime: Long?,
    val editedBy: Long?,
    val hasQuote: Boolean?,
    val quotedPostId: Long?,
    val content: String?,           // HTML (stripTags=false)
    val likes: Int?,
    val dislikes: Int?,
)

/**
 * Domain model for a forum poll.
 */
data class ForumPoll(
    val question: String?,
    val answerCount: Int?,
    val answers: List<ForumPollAnswer>,
)

/**
 * Domain model for a poll answer option.
 */
data class ForumPollAnswer(
    val text: String?,
    val votes: Int?,
)

/**
 * Domain model for a forum user / author.
 */
data class ForumAuthor(
    val id: Long?,
    val username: String?,
    val karma: Int?,
)

/**
 * Domain model for a forum thread the user has subscribed to (Following tab).
 */
data class ForumSubscribedThread(
    val id: Long,
    val title: String,
    val forumId: Int,
    val replyCount: Int?,
    val lastPostTime: Long?,
)

/**
 * Domain model for a forum feed entry (Activity tab).
 */
data class ForumFeedEntry(
    val id: Long?,
    val type: String?,
    val threadId: Long?,
    val postId: Long?,
    val creator: ForumAuthor?,
    val createdTime: Long?,
    val content: String?,
)
