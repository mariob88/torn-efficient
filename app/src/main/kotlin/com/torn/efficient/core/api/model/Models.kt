package com.torn.efficient.core.api.model

import kotlinx.serialization.Serializable

/**
 * Hand-picked Torn API **v2** models — only the fields v0 renders.
 * Every field is optional/defaulted so a silent Torn change never crashes decode
 * (docs/performance-pitfalls.md #6 — model only the endpoints we use, leniently).
 *
 * A single `v2/user` multi-select call returns one object whose keys are the
 * requested selections: request `basic,bars,travel,job,money,jobpoints,
 * workstats,cooldowns,education,battlestats,organizedcrimes,faction,hof`, get
 * back `profile`, `bars`, `travel`, `job`, `money`, … (note: `basic` maps to
 * `profile`). Every selection is optional so a key without access to one block
 * still renders the rest.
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
    val jobpoints: JobPointsDto? = null,
    val workstats: WorkStatsDto? = null,
    val cooldowns: CooldownsDto? = null,
    val education: EducationDto? = null,
    val battlestats: BattleStatsDto? = null,
    val organizedcrimes: List<OrganizedCrimeDto>? = null,
    val faction: FactionDto? = null,
    val hof: HofDto? = null,
    /** Personal icons (`icons` selection); the brain icon carries the addiction %. */
    val icons: List<UserIconDto>? = null,
)

/** One entry of the `icons` selection: [id] plus the tooltip [title]/[description]. */
@Serializable
data class UserIconDto(
    val id: Int? = null,
    val title: String? = null,
    val description: String? = null,
)

@Serializable
data class ProfileDto(
    val id: Long? = null,
    val name: String? = null,
    val level: Int? = null,
    val gender: String? = null,
    val status: PlayerStatusDto? = null,
    /** Profile picture URL; only present when the `profile` selection is requested. */
    val image: String? = null,
    /**
     * "Donator" or "Subscriber"; null = free user. Drives the energy
     * recovery-pace override (issue #92): donators regenerate 5 energy
     * per 10 min, free users 5 per 15 min.
     */
    val donator_status: String? = null,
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
    val modifier: Double? = null,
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

/** Per-job point totals (`jobpoints`). Keys are lowercase job names ("army", "law", …). */
@Serializable
data class JobPointsDto(
    val jobs: Map<String, Int>? = null,
)

/** Working stats (`workstats`). */
@Serializable
data class WorkStatsDto(
    val endurance: Int? = null,
    val intelligence: Int? = null,
    val manual_labor: Int? = null,
    val total: Int? = null,
)

/**
 * Cooldown block (`cooldowns`). Values are **seconds remaining** (0 = ready),
 * *not* epoch timestamps — unlike most other v2 timers.
 */
@Serializable
data class CooldownsDto(
    val drug: Long? = null,
    val medical: Long? = null,
    val booster: Long? = null,
)

@Serializable
data class EducationDto(
    val complete: List<Int>? = null,
    val current: EducationCurrentDto? = null,
)

@Serializable
data class EducationCurrentDto(
    val id: Int? = null,
    /** Epoch seconds when the course completes. */
    val until: Long? = null,
)

/** Battle stats (`battlestats`) — note v2 calls accuracy **dexterity**. */
@Serializable
data class BattleStatsDto(
    val strength: BattleStatDto? = null,
    val defense: BattleStatDto? = null,
    val speed: BattleStatDto? = null,
    val dexterity: BattleStatDto? = null,
    val total: Long? = null,
)

@Serializable
data class BattleStatDto(
    val value: Long? = null,
    /** Net percentage modifier currently applied to the stat (e.g. -20 or 1.21). */
    val modifier: Double? = null,
    val modifiers: List<BattleStatModifierDto>? = null,
)

@Serializable
data class BattleStatModifierDto(
    val effect: String? = null,
    val value: Int? = null,
    val type: String? = null,
)

@Serializable
data class OrganizedCrimeDto(
    val id: Long? = null,
    val name: String? = null,
    val difficulty: Int? = null,
    val status: String? = null,
    val created_at: Long? = null,
    val planning_at: Long? = null,
    val executed_at: Long? = null,
    val ready_at: Long? = null,
    val expired_at: Long? = null,
)

@Serializable
data class FactionDto(
    val id: Long? = null,
    val name: String? = null,
    val tag: String? = null,
    val position: String? = null,
    val days_in_faction: Int? = null,
)

/** Hall-of-fame ranks (`hof`). Only the entries the status screen shows. */
@Serializable
data class HofDto(
    val attacks: HofEntryDto? = null,
    val defends: HofEntryDto? = null,
    val battle_stats: HofEntryDto? = null,
    val rank: HofEntryDto? = null,
    val level: HofEntryDto? = null,
)

@Serializable
data class HofEntryDto(
    val value: Long? = null,
    val rank: Long? = null,
)

/** `v2/faction?selections=rankedwars` envelope. */
@Serializable
data class RankedWarsDto(
    val rankedwars: List<RankedWarDto>? = null,
)

@Serializable
data class RankedWarDto(
    val id: Long? = null,
    val start: Long? = null,
    /** 0 while the war is still running (or scheduled). */
    val end: Long? = null,
    val target: Long? = null,
    val winner: Long? = null,
    val template: RankedWarTemplateDto? = null,
    val factions: List<RankedWarFactionDto>? = null,
)

@Serializable
data class RankedWarTemplateDto(
    val mode: String? = null,
    val rules: List<String>? = null,
)

@Serializable
data class RankedWarFactionDto(
    val id: Long? = null,
    val name: String? = null,
    val score: Long? = null,
    val chain: Long? = null,
)

/**
 * Merged multi-select `v2/faction` response (`members,chain,basic,rankedwars`).
 * Every key is optional so the same DTO also decodes the per-selection fallback
 * envelopes and the enemy bundle (which has no `rankedwars`).
 */
@Serializable
data class FactionWarBundleDto(
    val basic: FactionBasicDto? = null,
    val members: List<FactionMemberDto>? = null,
    val chain: FactionChainDto? = null,
    val rankedwars: List<RankedWarDto>? = null,
)

@Serializable
data class FactionBasicDto(
    val id: Long? = null,
    val name: String? = null,
    val tag: String? = null,
    val respect: Long? = null,
    val rank: FactionRankDto? = null,
    val members: Int? = null,
    val capacity: Int? = null,
    val best_chain: Int? = null,
    val days_old: Int? = null,
)

@Serializable
data class FactionRankDto(
    val level: Int? = null,
    val name: String? = null,
    val division: Int? = null,
    val position: Int? = null,
)

@Serializable
data class FactionMemberDto(
    val id: Long? = null,
    val name: String? = null,
    val position: String? = null,
    val level: Int? = null,
    val days_in_faction: Int? = null,
    val is_revivable: Boolean? = null,
    val is_on_wall: Boolean? = null,
    val has_early_discharge: Boolean? = null,
    val last_action: LastActionDto? = null,
    val status: MemberStatusDto? = null,
)

@Serializable
data class LastActionDto(
    val status: String? = null,
    val timestamp: Long? = null,
    val relative: String? = null,
)

/** Shared player/member status block (`state`, `description`, `until`, `color`). */
@Serializable
data class MemberStatusDto(
    val state: String? = null,
    val description: String? = null,
    val until: Long? = null,
    val color: String? = null,
)

@Serializable
data class FactionChainDto(
    val current: Int? = null,
    val max: Int? = null,
    /** Seconds until the chain breaks. */
    val timeout: Int? = null,
    val modifier: Double? = null,
    /** Seconds remaining on the chain cooldown. */
    val cooldown: Long? = null,
    val start: Long? = null,
    val end: Long? = null,
)

/** `v2/user/<id>/profile` envelope (the payload is wrapped in `profile`). */
@Serializable
data class UserProfileDto(
    val profile: UserProfileInnerDto? = null,
)

@Serializable
data class UserProfileInnerDto(
    val id: Long? = null,
    val name: String? = null,
    val level: Int? = null,
    val rank: String? = null,
    val title: String? = null,
    val age: Int? = null,
    val faction_id: Long? = null,
    val revivable: Boolean? = null,
    val status: MemberStatusDto? = null,
    val last_action: LastActionDto? = null,
    val awards: Int? = null,
    val friends: Int? = null,
    val enemies: Int? = null,
    val life: LifeDto? = null,
)

@Serializable
data class LifeDto(
    val current: Int? = null,
    val maximum: Int? = null,
)

/** `v2/torn/education` envelope — used to resolve a course id to its name. */
@Serializable
data class EducationCoursesDto(
    val education: List<EducationSubjectDto>? = null,
)

@Serializable
data class EducationSubjectDto(
    val name: String? = null,
    val courses: List<EducationCourseDto>? = null,
)

@Serializable
data class EducationCourseDto(
    val id: Int? = null,
    val code: String? = null,
    val name: String? = null,
    val duration: Long? = null,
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
