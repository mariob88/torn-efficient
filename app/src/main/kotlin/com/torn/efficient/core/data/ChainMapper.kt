package com.torn.efficient.core.data

import com.torn.efficient.core.api.model.FactionMemberDto
import com.torn.efficient.core.api.model.UserBasicProfileDto
import com.torn.efficient.core.api.model.UserListRowDto
import com.torn.efficient.core.api.model.UserSearchRowDto
import com.torn.efficient.core.data.db.ChainOrigin
import com.torn.efficient.core.data.db.ChainTargetEntity
import com.torn.efficient.core.model.ChainPlayer

/**
 * Maps DTO rows and persisted entities to the domain [ChainPlayer] model
 * (plan §5.2). Torn DTO fields are all nullable by convention (silent Torn
 * changes never crash decode), so every mapping coerces with sane defaults.
 */
object ChainMapper {

    /** Persisted entity → domain. Origin strings are lenient (legacy rows). */
    fun fromEntity(entity: ChainTargetEntity): ChainPlayer = ChainPlayer(
        targetId = entity.id,
        playerId = entity.playerId,
        name = entity.name,
        level = entity.level,
        factionId = entity.factionId,
        state = entity.state,
        until = entity.statusUntil,
        lastActionStatus = entity.lastActionStatus,
        lastActionAt = entity.lastActionAt,
        origin = runCatching { ChainOrigin.valueOf(entity.origin) }.getOrDefault(ChainOrigin.MANUAL),
        originRef = entity.originRef,
        position = entity.position,
    )

    /**
     * `v2/user/list` row (Targets/Enemies) → domain. The origin tells the
     * two lists apart ([ChainOrigin.TARGET]/[ChainOrigin.ENEMY]); importers
     * pass the position to append at.
     */
    fun fromListRow(row: UserListRowDto, origin: ChainOrigin, position: Int): ChainPlayer = ChainPlayer(
        targetId = 0L,
        playerId = row.id?.toInt(),
        name = row.name.orEmpty(),
        level = row.level,
        factionId = row.faction_id?.toInt(),
        state = row.status?.state,
        until = row.status?.until,
        lastActionStatus = row.last_action?.status,
        lastActionAt = row.last_action?.timestamp,
        origin = origin,
        originRef = null,
        position = position,
    )

    /**
     * `v2/faction/<id>/members` row → domain. The member row carries no
     * faction id, so the caller supplies the faction being watched.
     */
    fun fromMemberRow(row: FactionMemberDto, factionId: Long, position: Int): ChainPlayer = ChainPlayer(
        targetId = 0L,
        playerId = row.id?.toInt(),
        name = row.name.orEmpty(),
        level = row.level,
        factionId = factionId.toInt(),
        state = row.status?.state,
        until = row.status?.until,
        lastActionStatus = row.last_action?.status,
        lastActionAt = row.last_action?.timestamp,
        origin = ChainOrigin.FACTION,
        originRef = factionId.toInt(),
        position = position,
    )

    /**
     * `v2/user/search` row → domain (advanced search, plan §5.8). Search rows
     * carry no status block — state stays unknown (`null` = Ready) until the
     * importer enriches the row via [fromBasic] or the status sweep runs.
     * The `online` string shares the `last_action.status` value set.
     */
    fun fromSearchRow(row: UserSearchRowDto, position: Int): ChainPlayer = ChainPlayer(
        targetId = 0L,
        playerId = row.id?.toInt(),
        name = row.name.orEmpty(),
        level = row.level,
        factionId = row.faction_id?.toInt(),
        state = null,
        until = null,
        lastActionStatus = row.online,
        lastActionAt = null,
        origin = ChainOrigin.MANUAL,
        originRef = null,
        position = position,
    )

    /** `v2/user/<id>/basic` profile → domain (manual/by-id add path). */
    fun fromBasic(profile: UserBasicProfileDto, position: Int): ChainPlayer = ChainPlayer(
        targetId = 0L,
        playerId = profile.id?.toInt(),
        name = profile.name.orEmpty(),
        level = profile.level,
        factionId = null,
        state = profile.status?.state,
        until = profile.status?.until,
        lastActionStatus = null,
        lastActionAt = null,
        origin = ChainOrigin.MANUAL,
        originRef = null,
        position = position,
    )
}
