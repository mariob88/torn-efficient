package com.torn.efficient.core.model

import com.torn.efficient.core.data.db.ChainOrigin

/**
 * One chaining target (plan §5.2).
 *
 * A single type for list/search/import rows and manually added targets.
 * [state]/[until] are cached from the last API read; `null` means "unknown"
 * and renders as Ready (the state was not fetched yet, or the player exposes
 * none). [position] is the manual READY order — drag-to-reorder writes it;
 * UNAVAILABLE ordering is derived from `until`, never stored.
 */
data class ChainPlayer(
    val targetId: Long,
    val playerId: Int?,
    val name: String,
    val level: Int?,
    val factionId: Int?,
    val state: String?,
    val until: Long?,
    val lastActionStatus: String?,
    val lastActionAt: Long?,
    val origin: ChainOrigin,
    val originRef: Int?,
    val position: Int,
)

/** Derived, never stored — computed by [ChainSorter]. */
enum class ChainGroup { READY, UNAVAILABLE }

/** UNAVAILABLE states: anything that blocks an attack for now. */
private val UNAVAILABLE_STATES = setOf(
    "Hospital", "Jail", "Traveling", "Abroad", "Federal", "Fallen", "Dormant", "Awoken",
)

/** Ready iff the cached state is not one of the UNAVAILABLE states; unknown (`null`) counts as Ready. */
fun String?.isChainReady(): Boolean = this == null || this !in UNAVAILABLE_STATES

/**
 * Pure list math for the Chain tab (plan §5.2): group targets into
 * Ready/Unavailable and order them.
 */
object ChainSorter {

    /**
     * READY keeps the manual `position` order; UNAVAILABLE floats soonest-
     * to-free first (unknown `until` sinks to the bottom).
     */
    fun group(players: List<ChainPlayer>): Map<ChainGroup, List<ChainPlayer>> {
        val ready = players.filter { it.state.isChainReady() }
            .sortedWith(compareBy({ it.position }, { it.name.lowercase() }))
        val unavailable = players.filter { !it.state.isChainReady() }
            .sortedWith(compareBy({ it.until ?: Long.MAX_VALUE }, { it.name.lowercase() }))
        return mapOf(ChainGroup.READY to ready, ChainGroup.UNAVAILABLE to unavailable)
    }

    /** Single compare used by list animations. */
    fun compare(a: ChainPlayer, b: ChainPlayer, group: ChainGroup): Int = when (group) {
        ChainGroup.READY -> compareValuesBy(a, b, { it.position }, { it.name.lowercase() })
        ChainGroup.UNAVAILABLE -> compareValuesBy(a, b, { it.until ?: Long.MAX_VALUE }, { it.name.lowercase() })
    }
}
