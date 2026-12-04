package com.torn.efficient.core.api.model

import kotlinx.serialization.Serializable

/**
 * DTOs for the Torn forum API (v2).
 *
 * All fields are optional/defaulted so a silent Torn change never crashes decode
 * (docs/performance-pitfalls.md #6).
 */

// --- Categories -----------------------------------------------------------

@Serializable
data class ForumCategoriesResponse(
    val categories: List<ForumCategoryDto> = emptyList(),
)

@Serializable
data class ForumCategoryDto(
    val id: Int? = null,
    val title: String? = null,
    val acronym: String? = null,
    val threads: Int? = null,
)

// --- Authors / posts ------------------------------------------------------

@Serializable
data class ForumAuthorDto(
    val id: Long? = null,
    val username: String? = null,
    val karma: Int? = null,
)

// --- Threads --------------------------------------------------------------

@Serializable
data class ForumThreadDto(
    val id: Long? = null,
    val title: String? = null,
    val forum_id: Int? = null,
    val posts: Int? = null,       // replies, topic excluded
    val rating: Int? = null,
    val views: Long? = null,
    val author: ForumAuthorDto? = null,
    val last_poster: ForumAuthorDto? = null,
    val first_post_time: Long? = null,
    val last_post_time: Long? = null,
    val has_poll: Boolean? = null,
    val is_locked: Boolean? = null,
    val is_sticky: Boolean? = null,
)

@Serializable
data class ForumThreadExtendedDto(
    val id: Long? = null,
    val title: String? = null,
    val forum_id: Int? = null,
    val posts: Int? = null,
    val rating: Int? = null,
    val views: Long? = null,
    val author: ForumAuthorDto? = null,
    val last_poster: ForumAuthorDto? = null,
    val first_post_time: Long? = null,
    val last_post_time: Long? = null,
    val has_poll: Boolean? = null,
    val is_locked: Boolean? = null,
    val is_sticky: Boolean? = null,
    val content: String? = null,       // plain text
    val content_raw: String? = null,    // HTML, always available
    val poll: ForumPollDto? = null,
)

@Serializable
data class ForumThreadsResponse(
    val threads: List<ForumThreadDto> = emptyList(),
)

// --- Thread (extended) ----------------------------------------------------

@Serializable
data class ForumThreadResponse(
    val thread: ForumThreadExtendedDto? = null,
)

// --- Posts ----------------------------------------------------------------

@Serializable
data class ForumPostDto(
    val id: Long? = null,
    val thread_id: Long? = null,
    val author: ForumAuthorDto? = null,
    val is_legacy: Boolean? = null,
    val is_topic: Boolean? = null,
    val is_edited: Boolean? = null,
    val is_pinned: Boolean? = null,
    val created_time: Long? = null,
    val edited_by: Long? = null,      // user id, NOT a username (verified live)
    val has_quote: Boolean? = null,
    val quoted_post_id: Long? = null,
    val content: String? = null,      // HTML when stripTags=false
    val likes: Int? = null,
    val dislikes: Int? = null,
)

@Serializable
data class ForumPostsResponse(
    val posts: List<ForumPostDto> = emptyList(),
)

// --- Poll -----------------------------------------------------------------

@Serializable
data class ForumPollDto(
    val question: String? = null,
    val answers_count: Int? = null,
    val answers: List<ForumPollAnswerDto> = emptyList(),
)

@Serializable
data class ForumPollAnswerDto(
    val answer: String? = null,
    val votes: Int? = null,
)

// --- User forum endpoints -------------------------------------------------

@Serializable
data class ForumSubscribedThreadsResponse(
    val forumSubscribedThreads: List<ForumSubscribedThreadDto> = emptyList(),
)

@Serializable
data class ForumSubscribedThreadDto(
    val id: Long? = null,
    val title: String? = null,
    val forum_id: Int? = null,
    val posts: Int? = null,
    val last_post_time: Long? = null,
)

@Serializable
data class ForumFeedResponse(
    val forumFeed: List<ForumFeedEntryDto> = emptyList(),
)

@Serializable
data class ForumFeedEntryDto(
    val id: Long? = null,
    val type: String? = null,
    val thread_id: Long? = null,
    val post_id: Long? = null,
    val creator: ForumAuthorDto? = null,
    val created_time: Long? = null,
    val content: String? = null,
)

@Serializable
data class ForumUserThreadsResponse(
    val forumThreads: List<ForumThreadDto> = emptyList(),
)

@Serializable
data class ForumUserPostsResponse(
    val forumPosts: List<ForumPostDto> = emptyList(),
)
