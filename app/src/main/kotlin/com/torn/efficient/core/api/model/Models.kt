package com.torn.efficient.core.api.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Hand-picked Torn API v1 models — only the fields v0 renders.
 * Every field is optional/defaulted so a silent Torn change never crashes decode
 * (docs/performance-pitfalls.md #6, possible-implementation.md risk #4).
 *
 * A single `user` multi-select call returns one object whose keys are the
 * requested selections (`basic`, `bars`, `cooldowns`, `travel`, `job`).
 */
@Serializable
data class UserStatusDto(
    val basic: BasicDto? = null,
    val bars: BarsDto? = null,
    val cooldowns: CooldownsDto? = null,
    val travel: TravelDto? = null,
    val job: JobDto? = null,
)

@Serializable
data class BasicDto(
    val player_id: Long? = null,
    val name: String? = null,
    val level: Int? = null,
    val rank: String? = null,
    val status: String? = null,
    val gender: String? = null,
    val friend_count: Int? = null,
    val enemy_count: Int? = null,
)

@Serializable
data class BarsDto(
    val happy: Int? = null,
    val energy: Int? = null,
    val nerve: Int? = null,
    val health: Int? = null,
    val chain: Int? = null,
    val money: Long? = null,
)

@Serializable
data class CooldownsDto(
    val drug: Int? = null,
    val medical: Int? = null,
    val kick: Int? = null,
    val trading: Int? = null,
    val bazaar: Int? = null,
    val message: Int? = null,
)

@Serializable
data class TravelDto(
    val destination: String? = null,
    val departed: Long? = null,
    val arrived: Long? = null,
    val timestamp: Long? = null,
)

@Serializable
data class JobDto(
    val job: Int? = null,
    val job_name: String? = null,
    val job_last_updated: Long? = null,
    val job_remaining: Long? = null,
)

/**
 * Events feed. The `events` selection returns a list under `events`; each entry
 * carries a human string, a timestamp and an arbitrary `data` object we keep raw.
 */
@Serializable
data class EventsDto(
    val events: List<EventDto>? = null,
)

@Serializable
data class EventDto(
    val event: String? = null,
    val timestamp: Long? = null,
    val data: String? = null,
)

/** Error envelope the API returns (often with HTTP 200). */
@Serializable
data class ApiErrorDto(
    val error: ApiErrorBody? = null,
    val status: String? = null,
)

@Serializable
data class ApiErrorBody(
    val code: Int? = null,
    val error: String? = null,
)