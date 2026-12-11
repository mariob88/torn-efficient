package com.torn.efficient.core.api

import com.torn.efficient.core.api.model.FactionChainDto
import com.torn.efficient.core.api.model.FactionMemberDto
import com.torn.efficient.core.api.model.FactionWarBundleDto
import com.torn.efficient.core.api.model.RankedWarDto
import com.torn.efficient.core.api.model.UserProfileInnerDto
import com.torn.efficient.core.model.PlayerScout
import com.torn.efficient.core.model.WarChain
import com.torn.efficient.core.model.WarInfo
import com.torn.efficient.core.model.WarMember
import com.torn.efficient.core.model.WarSide

/**
 * Pure DTO → domain mapping for the faction-war window. Kept separate from
 * [TornApiV2] so the API client stays readable and every mapping rule is
 * unit-testable.
 *
 * Foreign factions never expose `is_in_oc` / revive settings, so those fields
 * are simply absent here (they are not rendered as real data).
 */
internal fun FactionWarBundleDto.toWarSide(factionId: Long): WarSide = WarSide(
    id = basic?.id ?: factionId,
    name = basic?.name.orEmpty(),
    tag = basic?.tag,
    respect = basic?.respect,
    rank = basic?.rank?.name,
    memberCount = basic?.members ?: members?.size,
    capacity = basic?.capacity,
    bestChain = basic?.best_chain,
    daysOld = basic?.days_old,
    chain = chain?.toDomain(),
)

/** Members with a usable id/name; anything malformed is dropped, never thrown on. */
internal fun FactionWarBundleDto.toWarMembers(): List<WarMember> =
    members.orEmpty().mapNotNull { it.toDomain() }

internal fun FactionMemberDto.toDomain(): WarMember? {
    val id = id ?: return null
    val name = name ?: return null
    return WarMember(
        id = id,
        name = name,
        position = position,
        level = level,
        daysInFaction = days_in_faction,
        isRevivable = is_revivable == true,
        isOnWall = is_on_wall == true,
        hasEarlyDischarge = has_early_discharge == true,
        statusState = status?.state,
        statusDescription = status?.description,
        statusUntil = status?.until?.takeIf { it > 0 },
        lastActionStatus = last_action?.status,
        lastActionAt = last_action?.timestamp?.takeIf { it > 0 },
        lastActionRelative = last_action?.relative,
    )
}

internal fun FactionChainDto.toDomain(): WarChain = WarChain(
    current = current ?: 0,
    max = max ?: 0,
    timeoutSeconds = timeout?.takeIf { it > 0 },
    modifier = modifier,
    cooldownSeconds = cooldown,
    start = start?.takeIf { it > 0 },
    end = end?.takeIf { it > 0 },
)

/** Pick a war's sides and fold them into the cheap domain snapshot. */
internal fun RankedWarDto.toWarInfo(ourFactionId: Long): WarInfo? {
    val sides = factions.orEmpty()
    val ours = sides.firstOrNull { it.id == ourFactionId } ?: return null
    val theirs = sides.firstOrNull { it.id != ourFactionId }
    return WarInfo(
        opponentName = theirs?.name,
        mode = template?.mode,
        ourScore = ours.score ?: 0L,
        theirScore = theirs?.score ?: 0L,
        target = target?.takeIf { it > 0 },
        start = start?.takeIf { it > 0 },
        end = end?.takeIf { it > 0 },
        warId = id?.takeIf { it > 0 },
        opponentId = theirs?.id,
        opponentTag = null, // filled from the enemy bundle
        rules = template?.rules.orEmpty(),
        ourChain = (ours.chain ?: 0L).toInt(),
        theirChain = (theirs?.chain ?: 0L).toInt(),
        winnerId = winner?.takeIf { it > 0 },
    )
}

internal fun UserProfileInnerDto.toPlayerScout(playerId: Long): PlayerScout = PlayerScout(
    id = id ?: playerId,
    name = name ?: "Unknown",
    level = level,
    rank = rank,
    title = title,
    ageDays = age,
    factionId = faction_id,
    statusDescription = status?.description,
    statusState = status?.state,
    statusUntil = status?.until?.takeIf { it > 0 },
    lastActionStatus = last_action?.status,
    lastActionRelative = last_action?.relative,
    revivable = revivable,
    awards = awards,
    friends = friends,
    enemies = enemies,
    lifeCurrent = life?.current,
    lifeMax = life?.maximum,
)
