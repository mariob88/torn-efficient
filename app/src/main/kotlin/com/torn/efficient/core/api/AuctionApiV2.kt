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
        // The cursor parameter name follows the category's sort direction
        // (observed on the live API 2026-12-29): ongoing lists sort ascending,
        // so the forward cursor is `from=`; complete sorts descending, so the
        // older page is behind `to=` on `links.prev`.
        val cursorParam = cat.cursorParam
        val params = buildMap {
            put("cat", cat.wire)
            put("limit", limit.coerceIn(1, 100).toString())
            put("comment", "torn-efficient")
            if (!cursor.isNullOrBlank()) put(cursorParam, cursor)
        }
        val json = requester.request(
            "market/auctionhouse",
            params,
            priority = ApiPriority.USER,
            coalesceKey = "auctions:${cat.wire}:${cursor.orEmpty()}",
        )
        val dto = TornJson.decodeFromString<AuctionHouseResponseDto>(json)
        val listings = dto.auctionhouse.orEmpty().map { it.toDomain() }
        val cursorLink = when (cat) {
            AuctionCategory.ONGOING -> dto.metadata?.links?.next
            AuctionCategory.COMPLETE -> dto.metadata?.links?.prev
        }
        return AuctionPage(
            listings = listings,
            nextCursor = extractCursorParam(cursorLink, cursorParam),
            delaySeconds = dto.auctionhouse_delay,
        )
    }

    override suspend fun getItemAuctionHistory(
        itemId: Long,
        limit: Int,
        cursor: String?,
    ): AuctionPage {
        // Per-item complete history is descending like the global complete
        // feed (observed live 2026-12-30): older sales are behind `to=` on
        // `links.prev`.
        val cursorParam = AuctionCategory.COMPLETE.cursorParam
        val params = buildMap {
            put("cat", AuctionCategory.COMPLETE.wire)
            put("limit", limit.coerceIn(1, 100).toString())
            put("comment", "torn-efficient")
            if (!cursor.isNullOrBlank()) put(cursorParam, cursor)
        }
        val json = requester.request(
            "market/$itemId/auctionhouse",
            params,
            priority = ApiPriority.USER,
            coalesceKey = "auctions:item:$itemId:${cursor.orEmpty()}",
        )
        val dto = TornJson.decodeFromString<AuctionHouseResponseDto>(json)
        val listings = dto.auctionhouse.orEmpty().map { it.toDomain() }
        return AuctionPage(
            listings = listings,
            nextCursor = extractCursorParam(dto.metadata?.links?.prev, cursorParam),
        )
    }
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