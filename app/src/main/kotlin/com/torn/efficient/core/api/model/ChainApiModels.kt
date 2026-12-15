package com.torn.efficient.core.api.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTOs for the chain-watcher endpoints (see docs-site reference/endpoints.md).
 * Same lenient convention as [Models]: every field is optional/defaulted so a
 * silent Torn change never crashes decode. Shapes verified against the live API
 * on 2026-12-15 (see plan §2.8); fixtures in `ChainApiTest` are redacted copies.
 */

/** Torn's `_metadata` pagination block (v2 list/search endpoints). */
@Serializable
data class ApiMetadataDto(
    val links: ApiLinksDto? = null,
    val total: Long? = null,
)

/** Pagination links; `next`/`prev` are absolute URLs without the API key. */
@Serializable
data class ApiLinksDto(
    val prev: String? = null,
    val next: String? = null,
)

/**
 * One row of `v2/user/list` (Targets/Enemies). Note `faction_id` is nullable
 * here (players can leave factions) and there is no `online` string — status
 * comes as the shared status block.
 */
@Serializable
data class UserListRowDto(
    val id: Long? = null,
    val name: String? = null,
    val level: Int? = null,
    val faction_id: Long? = null,
    val status: MemberStatusDto? = null,
    val last_action: LastActionDto? = null,
)

/** `v2/user/list` envelope (`cat=Targets|Enemies`, needs a Limited key). */
@Serializable
data class UserListResponseDto(
    val list: List<UserListRowDto>? = null,
    @SerialName("_metadata") val metadata: ApiMetadataDto? = null,
)

/**
 * One row of `v2/user/search`. Search rows carry **no status object** — only
 * an `online` string (`Online|Idle|Offline`); enrich via `v2/user/<id>/basic`.
 */
@Serializable
data class UserSearchRowDto(
    val id: Long? = null,
    val name: String? = null,
    val level: Int? = null,
    val online: String? = null,
    val faction_id: Long? = null,
    val icons: List<UserSearchIconDto>? = null,
)

/** Decorative badge on a search row (gender, donator, faction, …). */
@Serializable
data class UserSearchIconDto(
    val id: Int? = null,
    val title: String? = null,
    val description: String? = null,
)

/**
 * `v2/user/search` envelope. Hard-capped at 25 rows per call and throttled to
 * 20 searches/min per player; paging uses the `cursor` link in `_metadata`.
 */
@Serializable
data class UserSearchResponseDto(
    val search: List<UserSearchRowDto>? = null,
    @SerialName("_metadata") val metadata: ApiMetadataDto? = null,
)

/** `v2/faction/<id>/chain` envelope — the row reuses [ChainDto]. */
@Serializable
data class FactionChainResponseDto(
    val chain: ChainDto? = null,
)

/** `v2/faction/<id>/members` envelope — member rows reuse [FactionMemberDto]. */
@Serializable
data class FactionMembersResponseDto(
    val members: List<FactionMemberDto>? = null,
)


/** One row of `v2/faction/search` (faction lookup by name). */
@Serializable
data class FactionSearchRowDto(
    val id: Long? = null,
    val name: String? = null,
    val tag: String? = null,
    val respect: Long? = null,
    val members: Int? = null,
    val members_max: Int? = null,
    val leader: FactionLeaderDto? = null,
    val co_leader: FactionLeaderDto? = null,
    val is_destroyed: Boolean? = null,
    val is_recruiting: Boolean? = null,
)

/** Leader / co-leader stub on a faction search row. */
@Serializable
data class FactionLeaderDto(
    val id: Long? = null,
    val name: String? = null,
)

/** `v2/faction/search` envelope (`search` list + pagination metadata). */
@Serializable
data class FactionSearchResponseDto(
    val search: List<FactionSearchRowDto>? = null,
    @SerialName("_metadata") val metadata: ApiMetadataDto? = null,
)

/**
 * `v2/user/<id>/basic` envelope — the single-player status block
 * (`status.state` enum: Abroad|Awoken|Dormant|Fallen|Federal|Hospital|Jail|
 * Okay|Traveling).
 */
@Serializable
data class UserBasicResponseDto(
    val profile: UserBasicProfileDto? = null,
)

/** The `profile` block of `v2/user/<id>/basic`. */
@Serializable
data class UserBasicProfileDto(
    val id: Long? = null,
    val name: String? = null,
    val level: Int? = null,
    val gender: String? = null,
    val status: MemberStatusDto? = null,
)
