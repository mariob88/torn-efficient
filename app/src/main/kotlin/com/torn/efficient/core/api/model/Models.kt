package com.torn.efficient.core.api.model

import kotlinx.serialization.Serializable

/**
 * Hand-picked Torn API **v2** models — only the fields v0 renders.
 * Every field is optional/defaulted so a silent Torn change never crashes decode
 * (docs/performance-pitfalls.md #6, possible-implementation.md risk #4).
 *
 * A single `v2/user` multi-select call returns one object whose keys are the
 * requested selections: request `basic,bars,travel,job,money`, get back
 * `profile`, `bars`, `travel`, `job`, `money` (note: `basic` maps to `profile`).
 *
 * Shapes were verified against the live API (level-34 account), e.g.:
 * ```json
 * "bars": { "energy": {"current": 400, "maximum": 150, "increment": 5, "interval": 600} }
 * ```
 */
@Serializable
data class UserStatusDto(
    val profile: ProfileDto? = null,
    val bars: BarsDto? = null,
    val travel: TravelDto? = null,
    val job: JobDto? = null,
    val money: MoneyDto? = null,
)

@Serializable
data class ProfileDto(
    val id: Long? = null,
    val name: String? = null,
    val level: Int? = null,
    val gender: String? = null,
    val status: PlayerStatusDto? = null,
)

/** Player status block (`profile.status`): "OK", "Traveling from …", "Jailed", … */
@Serializable
data class PlayerStatusDto(
    val description: String? = null,
    val details: String? = null,
    val state: String? = null,
    val color: String? = null,
    val until: Long? = null,
    val plane_image_type: String? = null,
)

@Serializable
data class BarsDto(
    val energy: BarDto? = null,
    val nerve: BarDto? = null,
    /** Health is `life` in v2 (v1's `health` key does not exist). */
    val life: BarDto? = null,
    val happy: BarDto? = null,
    val chain: ChainDto? = null,
)

/** A regeneratable bar: current value, cap and the increment/interval that drives it. */
@Serializable
data class BarDto(
    val current: Int? = null,
    val maximum: Int? = null,
    /** Points added per tick (e.g. energy +5). */
    val increment: Int? = null,
    /** Seconds per tick (e.g. 600). Seconds per point = interval / increment. */
    val interval: Int? = null,
    val tick_time: Int? = null,
    val full_time: Int? = null,
)

/** Chain bar — uses `max`, not `maximum`, unlike the other bars. */
@Serializable
data class ChainDto(
    val id: Int? = null,
    val current: Int? = null,
    val max: Int? = null,
    val timeout: Int? = null,
    val modifier: Int? = null,
    val cooldown: Int? = null,
    val start: Long? = null,
    val end: Long? = null,
)

@Serializable
data class TravelDto(
    val destination: String? = null,
    val method: String? = null,
    val departed_at: Long? = null,
    val arrival_at: Long? = null,
    val time_left: Int? = null,
)

@Serializable
data class JobDto(
    val type: String? = null,
    val name: String? = null,
    /** Job position — e.g. "Major" in the Army. v2's closest thing to a rank. */
    val position: String? = null,
)

@Serializable
data class MoneyDto(
    val points: Int? = null,
    /** On-hand money (what v0 displays). */
    val wallet: Long? = null,
    val company: Long? = null,
    val vault: Long? = null,
    val cayman_bank: Long? = null,
    val city_bank: CityBankDto? = null,
    val daily_networth: Long? = null,
)

@Serializable
data class CityBankDto(
    val amount: Long? = null,
    val profit: Long? = null,
    val duration: Int? = null,
    val interest_rate: Double? = null,
    val invested_at: Long? = null,
    val until: Long? = null,
)

/**
 * Events feed (v2). Each entry carries a stable string `id`, a timestamp and
 * a human string (which may contain HTML markup — kept raw in v0).
 */
@Serializable
data class EventsDto(
    val events: List<EventDto>? = null,
)

@Serializable
data class EventDto(
    val id: String? = null,
    val timestamp: Long? = null,
    val event: String? = null,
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
