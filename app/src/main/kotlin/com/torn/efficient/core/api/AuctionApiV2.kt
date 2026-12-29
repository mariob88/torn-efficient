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
        val params = buildMap {
            put("cat", cat.wire)
            put("limit", limit.coerceIn(1, 100).toString())
            put("comment", "torn-efficient")
            if (!cursor.isNullOrBlank()) put("to", cursor)
        }
        val json = requester.request(
            "market/auctionhouse",
            params,
            priority = ApiPriority.USER,
            coalesceKey = "auctions:${cat.wire}:${cursor.orEmpty()}",
        )
        val dto = TornJson.decodeFromString<AuctionHouseResponseDto>(json)
        val listings = dto.auctionhouse.orEmpty().map { it.toDomain() }
        return AuctionPage(
            listings = listings,
            nextCursor = extractToCursor(dto.metadata?.links?.next),
            delaySeconds = dto.auctionhouse_delay,
        )
    }
}

/**
 * Extract the `to` cursor value from a Torn pagination link.
 *
 * `_metadata.links.next` is an absolute URL carrying the cursor as the `to`
 * query parameter (without the API key). The cursor is kept opaque (string):
 * the next request re-issues it through [TornUrl.build] so key handling stays
 * in one place. Returns null when the link is absent/malformed or carries no
 * `to` parameter — callers treat that as "no more pages".
 */
internal fun extractToCursor(link: String?): String? {
    if (link.isNullOrBlank()) return null
    return runCatching {
        URI(link).query
            ?.split('&')
            ?.firstOrNull { it.startsWith("to=") }
            ?.substringAfter('=')
            ?.let { URLDecoder.decode(it, "UTF-8") }
    }.getOrNull()?.takeIf { it.isNotBlank() }
}