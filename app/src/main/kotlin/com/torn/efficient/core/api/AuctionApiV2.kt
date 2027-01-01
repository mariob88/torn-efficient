package com.torn.efficient.core.api

import com.torn.efficient.core.api.model.AuctionHouseResponseDto
import com.torn.efficient.core.data.mapper.toDomain
import com.torn.efficient.core.model.AuctionCategory
import com.torn.efficient.core.model.AuctionPage
import java.net.URI
import java.net.URLDecoder

/**
 * Torn API **v2** auction house client — read-only.
 *
 * Every call goes through [TornRequester], which routes it through the shared
 * [RateGovernor]. This class assigns the priority class and coalescing key per
 * call site; it is otherwise a pure HTTP→DTO mapper.
 */
class AuctionApiV2(
    private val requester: TornRequester,
) : AuctionApi {

    override suspend fun getAuctionHouse(
        cat: AuctionCategory,
        limit: Int,
        cursor: String?,
    ): AuctionPage {
        val json = requester.request(
            "market/auctionhouse",
            params(cat, limit, cursor),
            priority = ApiPriority.USER,
            coalesceKey = "auctions:${cat.wire}:${cursor.orEmpty()}",
        )
        return decode(json).toPage(cat)
    }

    override suspend fun getItemAuctionHistory(
        itemId: Long,
        limit: Int,
        cursor: String?,
    ): AuctionPage {
        val json = requester.request(
            "market/$itemId/auctionhouse",
            params(AuctionCategory.COMPLETE, limit, cursor),
            priority = ApiPriority.USER,
            coalesceKey = "auctions:item:$itemId:${cursor.orEmpty()}",
        )
        return decode(json).toPage(AuctionCategory.COMPLETE)
    }

    override suspend fun getMyAuctionHouse(
        cat: AuctionCategory,
        limit: Int,
        cursor: String?,
    ): AuctionPage {
        // Own listings are sell-side (no `seller` field). Sort explicitly so
        // the paging direction is deterministic: ongoing ascending (soonest
        // end first -> next/from), complete descending (most recent first ->
        // prev/to), matching the global feed convention.
        val sort = if (cat == AuctionCategory.ONGOING) "ASC" else "DESC"
        val json = requester.request(
            "user/auctionhouse",
            params(cat, limit, cursor) + ("sort" to sort),
            priority = ApiPriority.USER,
            coalesceKey = "auctions:mine:${cat.wire}:${cursor.orEmpty()}",
        )
        return decode(json).toPage(cat)
    }

    private fun params(cat: AuctionCategory, limit: Int, cursor: String?): Map<String, String> =
        buildMap {
            put("cat", cat.wire)
            put("limit", limit.coerceIn(1, 100).toString())
            put("comment", "torn-efficient")
            if (!cursor.isNullOrBlank()) put(cat.cursorParam, cursor)
        }

    private fun decode(json: String): AuctionHouseResponseDto =
        TornJson.decodeFromString<AuctionHouseResponseDto>(json)
}

/**
 * Map a decoded auction response to a page of domain listings.
 *
 * The cursor parameter name follows the category's sort direction (observed
 * on the live API 2026-12-29/30): ongoing sorts ascending so the forward
 * cursor is `from=` on `links.next`; complete sorts descending so the older
 * page is behind `to=` on `links.prev`.
 */
private fun AuctionHouseResponseDto.toPage(cat: AuctionCategory): AuctionPage {
    val cursorLink = when (cat) {
        AuctionCategory.ONGOING -> metadata?.links?.next
        AuctionCategory.COMPLETE -> metadata?.links?.prev
    }
    return AuctionPage(
        listings = auctionhouse.orEmpty().map { it.toDomain() },
        nextCursor = extractCursorParam(cursorLink, cat.cursorParam),
        delaySeconds = auctionhouse_delay,
    )
}

/**
 * Extract [param]'s value from a Torn pagination link.
 *
 * `_metadata.links` entries are absolute URLs carrying the timestamp cursor as
 * a query parameter (without the API key). The cursor is kept opaque (string):
 * the next request re-issues it through [TornUrl.build] so key handling stays
 * in one place. Returns null when the link is absent/malformed or carries no
 * such parameter — callers treat that as "no more pages".
 */
internal fun extractCursorParam(link: String?, param: String): String? {
    if (link.isNullOrBlank()) return null
    return runCatching {
        URI(link).query
            ?.split('&')
            ?.firstOrNull { it.startsWith("$param=") }
            ?.substringAfter('=')
            ?.let { URLDecoder.decode(it, "UTF-8") }
    }.getOrNull()?.takeIf { it.isNotBlank() }
}
