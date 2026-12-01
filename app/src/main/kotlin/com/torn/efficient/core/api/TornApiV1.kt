package com.torn.efficient.core.api

import com.torn.efficient.core.api.model.ApiErrorDto
import com.torn.efficient.core.api.model.BarsDto
import com.torn.efficient.core.api.model.BasicDto
import com.torn.efficient.core.api.model.CooldownsDto
import com.torn.efficient.core.api.model.EventsDto
import com.torn.efficient.core.api.model.JobDto
import com.torn.efficient.core.api.model.TravelDto
import com.torn.efficient.core.api.model.UserStatusDto
import com.torn.efficient.core.model.GameRules
import com.torn.efficient.core.model.JobInfo
import com.torn.efficient.core.model.TornEvent
import com.torn.efficient.core.model.TravelInfo
import com.torn.efficient.core.model.UserStatus
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CoroutineScope

/**
 * Torn API v1 client (multi-select `user` endpoint) — the batching-friendly,
 * read-centric API. Every request is funnelled through a single [RateGovernor].
 *
 * The API key is read lazily from [keyProvider] so a key change takes effect
 * without rebuilding the client. The key is never logged or persisted here.
 */
class TornApiV1(
    private val keyProvider: suspend () -> String?,
    private val governor: RateGovernor,
    private val scope: CoroutineScope,
    private val client: HttpClient = defaultClient(),
) : TornApi {

    override suspend fun getStatus(): UserStatus = governor.call(ApiPriority.USER, key = "status") {
        val json = request(
            path = "user",
            parameters = mapOf(
                "selections" to "basic,bars,cooldowns,travel,job",
                "comment" to "torn-efficient",
            ),
        )
        val dto = TornJson.decodeFromString<UserStatusDto>(json)
        dto.toDomain()
    }

    override suspend fun getEvents(from: Long?, limit: Int): List<TornEvent> =
        governor.call(ApiPriority.USER, key = "events:$from:$limit") {
            val params = buildMap {
                put("selections", "events")
                put("limit", limit.toString())
                put("comment", "torn-efficient")
                if (from != null) put("from", from.toString())
            }
            val json = request("user", params)
            val dto = TornJson.decodeFromString<EventsDto>(json)
            dto.events.orEmpty().mapIndexedNotNull { index, e ->
                val text = e.event ?: return@mapIndexedNotNull null
                TornEvent(
                    id = "${e.timestamp ?: 0}:${index}:${text.hashCode()}",
                    text = text,
                    timestamp = e.timestamp ?: 0L,
                    data = e.data,
                )
            }
        }

    override suspend fun validateKey(): Boolean = try {
        governor.call(ApiPriority.USER, key = "validate") {
            request("user", mapOf("selections" to "basic", "comment" to "torn-efficient"))
            true
        }
    } catch (e: InvalidKeyException) {
        false
    }

    // --- internals ---------------------------------------------------------

    private suspend fun request(path: String, parameters: Map<String, String>): String {
        val key = keyProvider() ?: throw InvalidKeyException("No API key configured")
        val response: HttpResponse = try {
            client.get("https://api.torn.com/$path") {
                parameter("key", key)
                parameters.forEach { (k, v) -> parameter(k, v) }
            }
        } catch (t: Throwable) {
            throw t.toNetworkException()
        }
        val body = response.bodyAsText()
        if (response.status == HttpStatusCode.TooManyRequests) {
            throw RateLimitException("HTTP 429 from Torn")
        }
        if (response.status.value !in 200..299) {
            throw NetworkException("HTTP ${response.status.value} from Torn")
        }
        // Torn reports errors in the body with HTTP 200 — inspect before decoding.
        throwIfApiError(body)
        return body
    }

    private fun throwIfApiError(body: String) {
        val trimmed = body.trimStart()
        if (!trimmed.startsWith("{")) return
        val error = runCatching { TornJson.decodeFromString<ApiErrorDto>(body) }.getOrNull()
            ?: return
        val apiError = error.error ?: return
        val code = apiError.code ?: return
        if (code == 0) return
        val message = apiError.error ?: "API error $code"
        when (code) {
            2 -> throw InvalidKeyException(message)
            7 -> throw AccessLevelException(message)
            9, 10, 11 -> throw DailyLimitException(message)
            16 -> throw RateLimitException(message)
            else -> throw ApiResponseException(code, message)
        }
    }

    private fun Throwable.toNetworkException(): NetworkException =
        when (this) {
            is NetworkException -> this
            is HttpRequestTimeoutException -> NetworkException("Torn request timed out", this)
            else -> NetworkException("Network error contacting Torn", this)
        }

    private fun UserStatusDto.toDomain(): UserStatus {
        val basic = basic ?: BasicDto()
        val bars = bars ?: BarsDto()
        val cooldowns = cooldowns
        val level = basic.level ?: 1
        return UserStatus(
            playerId = basic.player_id ?: 0L,
            name = basic.name ?: "Unknown",
            level = level,
            rank = basic.rank,
            status = basic.status,
            energy = bars.energy ?: 0,
            nerve = bars.nerve ?: 0,
            health = bars.health ?: 0,
            happy = bars.happy ?: 0,
            money = bars.money ?: 0L,
            chain = bars.chain ?: 0,
            maxEnergy = GameRules.maxEnergy(level),
            maxNerve = GameRules.maxNerve(level),
            job = job?.toDomain(cooldowns),
            travel = travel?.toDomain(),
            lastUpdated = System.currentTimeMillis(),
        )
    }

    private fun JobDto.toDomain(cooldowns: CooldownsDto?): JobInfo? {
        val name = job_name ?: return null
        return JobInfo(
            name = name,
            startedAt = job_last_updated,
            remainingSeconds = job_remaining,
        )
    }

    private fun TravelDto.toDomain(): TravelInfo? {
        val departed = departed ?: return null
        if (departed == 0L && (arrived == null || arrived == 0L)) return null
        return TravelInfo(
            destination = destination,
            departed = departed.takeIf { it != 0L },
            arrived = arrived?.takeIf { it != 0L },
        )
    }

    companion object {
        fun defaultClient(): HttpClient = HttpClient(OkHttp) {
            install(ContentNegotiation) { json(TornJson) }
            defaultRequest {
                // A desktop-class UA avoids any mobile-client throttling; harmless for an API client.
                header("User-Agent", "torn-efficient/0.1 (Kotlin)")
            }
            expectSuccess = false
        }
    }
}