package com.torn.efficient.core.api

import com.torn.efficient.core.api.model.ApiErrorDto
import com.torn.efficient.core.api.model.BarDto
import com.torn.efficient.core.api.model.BarsDto
import com.torn.efficient.core.api.model.EventsDto
import com.torn.efficient.core.api.model.JobDto
import com.torn.efficient.core.api.model.ProfileDto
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
 * Torn API **v2** client (multi-select `user` endpoint) — the batching-friendly,
 * read-centric API. Every request is funnelled through a single [RateGovernor].
 *
 * A single `getStatus` call requests `basic,bars,travel,job,money` and maps the
 * response back to [UserStatus]. Bar **caps** come from the live API
 * (`bars.*.maximum`, chain `max`) — the real values depend on level, donator
 * status, property and modifiers — so [GameRules] figures are only a fallback
 * when the API omits a bar. Regen is derived from each bar's
 * `interval/increment` (seconds per point) with [GameRules] as a fallback.
 *
 * The API key is read lazily from [keyProvider] so a key change takes effect
 * without rebuilding the client. The key is never logged or persisted here.
 */
class TornApiV2(
    private val keyProvider: suspend () -> String?,
    private val governor: RateGovernor,
    private val scope: CoroutineScope,
    private val client: HttpClient = defaultClient(),
) : TornApi {

    override suspend fun getStatus(): UserStatus = governor.call(ApiPriority.USER, key = "status") {
        val json = request(
            path = "user",
            parameters = mapOf(
                "selections" to "basic,bars,travel,job,money",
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
            dto.events.orEmpty().mapNotNull { e ->
                val text = e.event ?: return@mapNotNull null
                TornEvent(
                    // v2 `events[].id` is a stable string — use it verbatim.
                    id = e.id ?: "${e.timestamp ?: 0L}:${text.hashCode()}",
                    text = text,
                    timestamp = e.timestamp ?: 0L,
                    data = null, // v0 does not consume event data payloads.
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
            client.get("https://api.torn.com/v2/$path") {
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
        val profile = profile ?: ProfileDto()
        val bars = bars ?: BarsDto()
        val level = profile.level ?: 1
        val job = job?.toDomain()
        return UserStatus(
            playerId = profile.id ?: 0L,
            name = profile.name ?: "Unknown",
            level = level,
            // v2 `profile` has no rank field; the closest is the job position.
            rank = job?.position,
            status = profile.status?.description,
            energy = bars.energy?.current ?: 0,
            nerve = bars.nerve?.current ?: 0,
            health = bars.life?.current ?: 0,
            happy = bars.happy?.current ?: 0,
            money = money?.wallet ?: 0L,
            chain = bars.chain?.current ?: 0,
            maxEnergy = bars.energy?.maximum ?: GameRules.maxEnergy(level),
            maxNerve = bars.nerve?.maximum ?: GameRules.maxNerve(level),
            maxHealth = bars.life?.maximum ?: GameRules.MAX_HEALTH,
            maxHappy = bars.happy?.maximum ?: GameRules.MAX_HAPPY,
            energySecondsPerPoint = secondsPerPoint(bars.energy) ?: GameRules.ENERGY_REGEN_SECONDS,
            nerveSecondsPerPoint = secondsPerPoint(bars.nerve) ?: GameRules.NERVE_REGEN_SECONDS,
            job = job,
            travel = travel?.toDomain(),
            lastUpdated = System.currentTimeMillis(),
        )
    }

    /**
     * Seconds per single point of regen, from a bar's `increment`/`interval`
     * (e.g. energy +5 every 600s → 120s per point). Null when the API does not
     * report both, or the increment is non-positive.
     */
    private fun secondsPerPoint(bar: BarDto?): Int? {
        val increment = bar?.increment ?: return null
        val interval = bar?.interval ?: return null
        if (increment <= 0) return null
        return interval / increment
    }

    private fun JobDto.toDomain(): JobInfo? {
        val name = name ?: return null
        return JobInfo(name = name, position = position)
    }

    private fun TravelDto.toDomain(): TravelInfo? {
        val departed = departed_at ?: return null
        if (departed == 0L && (arrival_at == null || arrival_at == 0L)) return null
        return TravelInfo(
            destination = destination,
            departed = departed.takeIf { it != 0L },
            arrived = arrival_at?.takeIf { it != 0L },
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
