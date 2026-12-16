package com.torn.efficient.core.api

import com.torn.efficient.core.api.model.FfScouterCheckKeyDto
import com.torn.efficient.core.api.model.FfScouterErrorDto
import com.torn.efficient.core.api.model.FfScouterStatsDto
import com.torn.efficient.core.model.EstimateSource
import com.torn.efficient.core.model.FfScouterKeyStatus
import com.torn.efficient.core.model.PlayerEstimate
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText

/**
 * FFScouter client over the same hardened Ktor transport as the Torn clients
 * ([TornHttp]), but with its own URL builder and no Torn rate governor: FFScouter
 * has separate limits (120/min per IP for `get-stats`) and its own guidance
 * (batch calls, cache aggressively), so sharing the 15/min Torn budget would
 * only add latency.
 *
 * Error mapping mirrors [TornApiV2]: inspect the body (`code`) before the status,
 * because FFScouter reports domain errors with 4xx.
 */
class FfScouterApiV1(
    private val keyProvider: suspend () -> String?,
    private val client: HttpClient,
) : FfScouterApi {

    override suspend fun stats(playerIds: Collection<Long>): Map<Long, PlayerEstimate> {
        if (playerIds.isEmpty()) return emptyMap()
        val body = request(
            path = "api/v1/get-stats",
            parameters = mapOf("targets" to playerIds.joinToString(",")),
        )
        val rows = decode<List<FfScouterStatsDto>>(body)
        return rows.mapNotNull { it.toDomain() }.associateBy { it.playerId }
    }

    override suspend fun checkKey(): FfScouterKeyStatus {
        val body = request(path = "api/v1/check-key")
        val dto = decode<FfScouterCheckKeyDto>(body)
        return FfScouterKeyStatus(
            registered = dto.isRegistered,
            premium = dto.isPremium,
            premiumExpiresAt = dto.premiumExpiresAt,
            policyUpdateRequired = dto.policyUpdateRequired,
        )
    }

    // --- internals ---------------------------------------------------------

    private suspend fun request(
        path: String,
        parameters: Map<String, String> = emptyMap(),
    ): String {
        val key = keyProvider()?.takeIf { it.isNotBlank() }
            ?: throw InvalidKeyException("No API key configured")
        // SEC-01: the key lives in the query string, so the full URL is a secret.
        val url = FfScouterUrl.build(path, parameters, key)
        val response: HttpResponse = try {
            client.get(url)
        } catch (t: Throwable) {
            throw t.toNetworkException()
        }
        val body = response.bodyAsText()
        if (response.status.value !in 200..299) {
            throw toApiException(response.status.value, body)
        }
        return body
    }

    /** Decodes leniently; a shape change degrades to an error, never a crash. */
    private inline fun <reified T> decode(body: String): T =
        runCatching { TornJson.decodeFromString<T>(body) }
            .getOrElse {
                throw NetworkException("Couldn't read FFScouter's response")
            }

    /**
     * Body `code` wins over the HTTP status: FFScouter returns 400/401/403 with
     * a structured code (1/2/6/21/4010/4011).
     */
    private fun toApiException(status: Int, body: String): ApiException {
        val parsed = runCatching { TornJson.decodeFromString<FfScouterErrorDto>(body) }.getOrNull()
        val code = parsed?.code
        return when {
            code == CODE_NOT_REGISTERED -> KeyNotRegisteredException(
                parsed?.error ?: "API key is not registered with FFScouter",
            )

            code == CODE_BANNED_ACCOUNT || code == CODE_BANNED_FACTION ->
                ApiResponseException(code, parsed?.error ?: "Banned from FFScouter")

            code == CODE_KEY_REQUIRED || code == CODE_KEY_FORMAT -> InvalidKeyException(
                parsed?.error ?: "Invalid API key format",
            )

            code == CODE_RATE_LIMITED -> RateLimitException(
                message = "FFScouter rate limit exceeded",
                retryAfterSeconds = parsed?.retryAfterSeconds,
            )

            code != null -> ApiResponseException(code, parsed?.error ?: "FFScouter error")
            status == 429 -> RateLimitException("HTTP 429 from FFScouter")
            else -> NetworkException("HTTP $status from FFScouter")
        }
    }

    /**
     * SEC-01: Ktor's timeout messages embed the full request URL, so the raw
     * throwable is never attached as a cause.
     */
    private fun Throwable.toNetworkException(): NetworkException =
        when (this) {
            is NetworkException -> this
            is HttpRequestTimeoutException ->
                NetworkException("FFScouter request timed out", FfScouterUrl.redactCause(this))
            else -> NetworkException("Network error contacting FFScouter", FfScouterUrl.redactCause(this))
        }

    private fun FfScouterStatsDto.toDomain(): PlayerEstimate? {
        if (playerId <= 0) return null
        return PlayerEstimate(
            playerId = playerId,
            fairFight = fairFight,
            bsEstimate = bsEstimate,
            bsEstimateHuman = bsEstimateHuman?.takeIf { it.isNotBlank() },
            source = EstimateSource.from(source),
            updatedAt = lastUpdated,
            distributionHuman = distribution?.distributionHuman?.takeIf { it.isNotBlank() },
        )
    }

    private companion object {
        // FFScouter error codes (`reference/endpoints.md`).
        const val CODE_KEY_REQUIRED = 1
        const val CODE_KEY_FORMAT = 2
        const val CODE_NOT_REGISTERED = 6
        const val CODE_RATE_LIMITED = 21
        const val CODE_BANNED_ACCOUNT = 4010
        const val CODE_BANNED_FACTION = 4011
    }
}
