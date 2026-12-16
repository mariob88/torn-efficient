package com.torn.efficient.core.model

/**
 * Pure helpers for the faction-war window: member status classification,
 * sorting, score fractions and online counts. No Android or Compose types, so
 * every rule here is unit-testable.
 */
enum class MemberStatusKind { ONLINE, IDLE, OFFLINE, HOSPITAL, JAIL, TRAVELING, OTHER }

/**
 * Classify a member for the status dot and the sort order.
 *
 * `Okay` members are split by their last-action state; hospital/jail/travel and
 * the faction-less states win over the last action.
 */
fun WarMember.statusKind(): MemberStatusKind = when (statusState?.lowercase()) {
    "hospital" -> MemberStatusKind.HOSPITAL
    "jail", "federal" -> MemberStatusKind.JAIL
    "traveling", "abroad" -> MemberStatusKind.TRAVELING
    "awoken", "dormant", "fallen" -> MemberStatusKind.OTHER
    else -> when (lastActionStatus?.lowercase()) {
        "online" -> MemberStatusKind.ONLINE
        "idle" -> MemberStatusKind.IDLE
        "offline" -> MemberStatusKind.OFFLINE
        else -> MemberStatusKind.OTHER
    }
}

private fun MemberStatusKind.sortRank(): Int = when (this) {
    MemberStatusKind.ONLINE -> 0
    MemberStatusKind.IDLE -> 1
    MemberStatusKind.OFFLINE -> 2
    MemberStatusKind.HOSPITAL -> 3
    MemberStatusKind.TRAVELING -> 4
    MemberStatusKind.JAIL -> 5
    MemberStatusKind.OTHER -> 6
}

/**
 * The "By stats" chip cycle (ADR-009): OFF → DESC → ASC → OFF. Unknown
 * estimates always sort last, whichever direction is active.
 */
enum class StatsSortMode { OFF, DESC, ASC }

/** Next state of the [StatsSortMode] cycle. */
fun StatsSortMode.next(): StatsSortMode = when (this) {
    StatsSortMode.OFF -> StatsSortMode.DESC
    StatsSortMode.DESC -> StatsSortMode.ASC
    StatsSortMode.ASC -> StatsSortMode.OFF
}

/**
 * Display order for a member column: Okay first (online → idle → offline), then
 * hospital (soonest release first), traveling, jail, and finally the
 * awoken/dormant/fallen states. Ties break by level (desc) and name.
 *
 * With [statsSort] active the column instead orders purely by the third-party
 * battle stat estimate from [statsOf] (DESC biggest first, ASC smallest first,
 * unknown estimates last and name breaking ties); the status ranking is
 * ignored (ADR-009).
 */
fun List<WarMember>.warSorted(
    statsSort: StatsSortMode = StatsSortMode.OFF,
    statsOf: (WarMember) -> Long? = { null },
): List<WarMember> = when (statsSort) {
    StatsSortMode.OFF -> sortedWith(
        compareBy<WarMember> { it.statusKind().sortRank() }
            .thenBy {
                if (it.statusKind() == MemberStatusKind.HOSPITAL) {
                    it.statusUntil ?: Long.MAX_VALUE
                } else {
                    0L
                }
            }
            .thenByDescending { it.level ?: 0 }
            .thenBy { it.name.lowercase() },
    )
    StatsSortMode.DESC -> sortedWith(
        compareByDescending<WarMember> { statsOf(it) ?: Long.MIN_VALUE }
            .thenBy { it.name.lowercase() },
    )
    StatsSortMode.ASC -> sortedWith(
        compareBy<WarMember> { statsOf(it) ?: Long.MAX_VALUE }
            .thenBy { it.name.lowercase() },
    )
}

/** 0f..1f progress toward [target]; 0 when there is no valid target. */
fun scoreFraction(score: Long, target: Long?): Float {
    if (target == null || target <= 0L) return 0f
    return (score.toFloat() / target.toFloat()).coerceIn(0f, 1f)
}

/** Members that are `Okay` and whose last action is `Online`. */
fun onlineCount(members: List<WarMember>): Int =
    members.count { it.statusKind() == MemberStatusKind.ONLINE }
