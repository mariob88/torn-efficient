package com.torn.efficient.core.model

/**
 * Live faction-war detail for the floating war window. **Not persisted**: it is
 * fetched only while the window is open (see the polling policy in the plan) and
 * lives in [com.torn.efficient.core.data.repo.FactionWarRepository]'s state flow.
 */
data class WarDetail(
    /** Null when no war is running or scheduled. */
    val war: WarInfo?,
    val ourSide: WarSide,
    /** Null when there is no war (or the enemy fetch failed). */
    val enemySide: WarSide?,
    val ourMembers: List<WarMember>,
    val enemyMembers: List<WarMember>,
    /** Wall-clock ms when this detail was fetched. */
    val fetchedAt: Long,
)

/** One side of a ranked war (our faction or the opponent). */
data class WarSide(
    val id: Long,
    val name: String,
    val tag: String?,
    val respect: Long? = null,
    val rank: String? = null,
    val memberCount: Int? = null,
    val capacity: Int? = null,
    val bestChain: Int? = null,
    val daysOld: Int? = null,
    val chain: WarChain? = null,
)

/** A faction chain snapshot (`/faction?selections=chain`). */
data class WarChain(
    val current: Int,
    val max: Int,
    /** Seconds until the chain breaks (0 = no chain). */
    val timeoutSeconds: Int? = null,
    val modifier: Double? = null,
    /** Seconds remaining on the chain cooldown (0 = ready). */
    val cooldownSeconds: Long? = null,
    val start: Long? = null,
    val end: Long? = null,
)

/** A faction member as returned by `/faction?selections=members`. */
data class WarMember(
    val id: Long,
    val name: String,
    val position: String? = null,
    val level: Int? = null,
    val daysInFaction: Int? = null,
    val isRevivable: Boolean = false,
    val isOnWall: Boolean = false,
    val hasEarlyDischarge: Boolean = false,
    /** One of Okay|Hospital|Jail|Traveling|Abroad|Awoken|Dormant|Fallen|Federal. */
    val statusState: String? = null,
    val statusDescription: String? = null,
    /** Epoch seconds; hospital/jail release time. */
    val statusUntil: Long? = null,
    /** One of Online|Idle|Offline. */
    val lastActionStatus: String? = null,
    /** Epoch seconds of the last action. */
    val lastActionAt: Long? = null,
    val lastActionRelative: String? = null,
)

/** Enriched player scout shown above the war window (`/user/<id>/profile`). */
data class PlayerScout(
    val id: Long,
    val name: String,
    val level: Int? = null,
    val rank: String? = null,
    val title: String? = null,
    val ageDays: Int? = null,
    val factionId: Long? = null,
    val statusDescription: String? = null,
    val statusState: String? = null,
    val statusUntil: Long? = null,
    val lastActionStatus: String? = null,
    val lastActionRelative: String? = null,
    val revivable: Boolean? = null,
    val awards: Int? = null,
    val friends: Int? = null,
    val enemies: Int? = null,
    val lifeCurrent: Int? = null,
    val lifeMax: Int? = null,
)
