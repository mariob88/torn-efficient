package com.torn.efficient.core.api

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Pure builder + validator for the `filters` parameter of `GET /user/search`
 * (plan §2.4). Kept free of Android/Ktor dependencies so it is trivially
 * unit-testable.
 *
 * Filter grammar (comma-separated groups, one value per fixed group):
 * - Relationship: exactly one of [Relationship] tokens.
 * - Last action: exactly one of [LastAction] tokens.
 * - Gender: exactly one of [Gender] tokens.
 * - Dynamic: `^(level|daysOld|offences):(=|!=|<=|>=|<|>):\d+$`, 0..n,
 *   independent of each other. The API accepts `!=` even though Torn's own
 *   UI does not offer it — [DynamicOp.NE] exists for round-tripping,
 *   the search sheet must not expose it.
 * - Faction list: `^factions:\d+(;\d+)*$` (semicolon-joined ids). Negates
 *   `inFaction`/`notInFaction` — never combine them.
 *
 * `name` is a separate query parameter, not a filter — see [Query].
 */
object SearchFilters {

    /** Relationship group — only one may appear in a query. */
    enum class Relationship(val token: String) {
        MARRIED("married"),
        NOT_MARRIED("notMarried"),
        TRAVELING("traveling"),
        NOT_TRAVELING("notTraveling"),
        IN_FACTION("inFaction"),
        NOT_IN_FACTION("notInFaction"),
        IN_COMPANY("inCompany"),
        NOT_IN_COMPANY("notInCompany"),
        IN_HOSPITAL("inHospital"),
        NOT_IN_HOSPITAL("notInHospital"),
        IN_JAIL("inJail"),
        NOT_IN_JAIL("notInJail"),
        IN_FEDERAL_JAIL("inFederalJail"),
        NOT_IN_FEDERAL_JAIL("notInFederalJail"),
    }

    /** Last-action group — only one may appear in a query. */
    enum class LastAction(val token: String) {
        NOW("lastActionNow"),
        RECENT("lastActionRecent"),
        HOUR_AGO("lastActionHourAgo"),
        DAY_AGO("lastActionDayAgo"),
        WEEK_AGO("lastActionWeekAgo"),
        MONTH_AGO("lastActionMonthAgo"),
        YEAR_AGO("lastActionYearAgo"),
    }

    /** Gender group — only one may appear in a query. */
    enum class Gender(val token: String) {
        MALE("male"),
        FEMALE("female"),
        ENBY("enby"),
    }

    /** Field of a dynamic (`level`/`daysOld`/`offences`) filter. */
    enum class DynamicField(val prefix: String) {
        LEVEL("level"),
        DAYS_OLD("daysOld"),
        OFFENCES("offences"),
    }

    /** Comparison operator of a dynamic filter. */
    enum class DynamicOp(val token: String) {
        EQ("="),
        NE("!="),
        LT("<"),
        LE("<="),
        GT(">"),
        GE(">="),
    }

    /** One dynamic filter, e.g. `level:>=:50`. */
    data class Dynamic(val field: DynamicField, val op: DynamicOp, val value: Long) {
        fun token(): String = "${field.prefix}:${op.token}:$value"
    }

    /** UI-level query; [SearchFilters.build] turns it into the API parameter. */
    data class Query(
        /** Substring name match — sent as the separate `name` parameter. */
        val name: String? = null,
        val relationship: Relationship? = null,
        val lastAction: LastAction? = null,
        val gender: Gender? = null,
        val dynamic: List<Dynamic> = emptyList(),
        /** Semicolon-joined faction id list; negates in/notInFaction. */
        val factionIds: List<Long> = emptyList(),
        /** Row offset paging (honoured by the API only for name searches). */
        val offset: Long = 0L,
        /** Opaque paging cursor from `_metadata.links.next` (nameless searches). */
        val cursor: String? = null,
    )

    private val dynamicRegex = Regex("^(level|daysOld|offences):(=|!=|<=|>=|<|>):(\\d+)$")
    private val factionsRegex = Regex("^factions:\\d+(;\\d+)*$")

    /**
     * Build the comma-separated `filters` parameter. Groups appear in a stable
     * order (relationship, last action, gender, dynamic, factions) so identical
     * queries coalesce to the same coalescing key. Returns `""` for an empty
     * query — callers should omit the parameter entirely then.
     */
    fun build(query: Query): String = buildList {
        query.relationship?.let { add(it.token) }
        query.lastAction?.let { add(it.token) }
        query.gender?.let { add(it.token) }
        query.dynamic.filter { it.value >= 0 }.forEach { add(it.token()) }
        if (query.factionIds.isNotEmpty()) {
            add("factions:" + query.factionIds.joinToString(";"))
        }
    }.joinToString(",")

    /** True if [token] is a well-formed dynamic filter per the API grammar. */
    fun isValidDynamic(token: String): Boolean = dynamicRegex.matches(token)

    /** True if [token] is a well-formed faction-list filter per the grammar. */
    fun isValidFactions(token: String): Boolean = factionsRegex.matches(token)

    /**
     * Parse a dynamic filter token (`level:>=:50`) back into its parts, or
     * null when the token does not match the grammar. Used to round-trip
     * persisted filters; malformed input is rejected, never forwarded.
     */
    fun parseDynamic(token: String): Dynamic? {
        val match = dynamicRegex.matchEntire(token) ?: return null
        val (prefix, op, value) = match.destructured
        val field = DynamicField.entries.firstOrNull { it.prefix == prefix } ?: return null
        val operator = DynamicOp.entries.firstOrNull { it.token == op } ?: return null
        return Dynamic(field, operator, value.toLongOrNull() ?: return null)
    }

    // --- persistence (last used filter set, plan §5.8) --------------------

    @Serializable
    private data class QueryDto(
        val name: String? = null,
        val relationship: String? = null,
        val lastAction: String? = null,
        val gender: String? = null,
        val dynamic: List<DynamicDto> = emptyList(),
        val factionIds: List<Long> = emptyList(),
    )

    @Serializable
    private data class DynamicDto(val field: String, val op: String, val value: Long)

    private val queryJson = Json { ignoreUnknownKeys = true }

    /**
     * Serialize the filter fields of [query] (paging state is deliberately
     * excluded — a restored search always starts at the first page).
     */
    fun encodeQuery(query: Query): String = queryJson.encodeToString(
        QueryDto(
            name = query.name,
            relationship = query.relationship?.name,
            lastAction = query.lastAction?.name,
            gender = query.gender?.name,
            dynamic = query.dynamic.map { DynamicDto(it.field.name, it.op.name, it.value) },
            factionIds = query.factionIds,
        )
    )

    /** Inverse of [encodeQuery]; null on any malformed input (never throws). */
    fun decodeQuery(json: String): Query? = runCatching {
        val dto = queryJson.decodeFromString<QueryDto>(json)
        Query(
            name = dto.name,
            relationship = dto.relationship?.let { Relationship.valueOf(it) },
            lastAction = dto.lastAction?.let { LastAction.valueOf(it) },
            gender = dto.gender?.let { Gender.valueOf(it) },
            dynamic = dto.dynamic.map {
                Dynamic(DynamicField.valueOf(it.field), DynamicOp.valueOf(it.op), it.value)
            },
            factionIds = dto.factionIds,
        )
    }.getOrNull()
}
