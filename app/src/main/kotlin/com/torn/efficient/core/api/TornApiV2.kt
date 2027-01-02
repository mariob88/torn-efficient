package com.torn.efficient.core.api

import android.util.Log
import com.torn.efficient.core.api.model.BarDto
import com.torn.efficient.core.api.model.BarsDto
import com.torn.efficient.core.api.model.BattleStatDto
import com.torn.efficient.core.api.model.BattleStatsDto
import com.torn.efficient.core.api.model.ChainDto
import com.torn.efficient.core.api.model.CityBankDto
import com.torn.efficient.core.api.model.CooldownsDto
import com.torn.efficient.core.api.model.EducationCoursesDto
import com.torn.efficient.core.api.model.EducationDto
import com.torn.efficient.core.api.model.EventsDto
import com.torn.efficient.core.api.model.FactionChainResponseDto
import com.torn.efficient.core.api.model.FactionDto
import com.torn.efficient.core.api.model.FactionMemberDto
import com.torn.efficient.core.api.model.FactionMembersResponseDto
import com.torn.efficient.core.api.model.FactionSearchResponseDto
import com.torn.efficient.core.api.model.FactionSearchRowDto
import com.torn.efficient.core.api.model.FactionWarBundleDto
import com.torn.efficient.core.api.model.HofDto
import com.torn.efficient.core.api.model.JobDto
import com.torn.efficient.core.api.model.OrganizedCrimeDto
import com.torn.efficient.core.api.model.ProfileDto
import com.torn.efficient.core.api.model.RankedWarsDto
import com.torn.efficient.core.api.model.StockDetailResponseDto
import com.torn.efficient.core.api.model.StocksResponseDto
import com.torn.efficient.core.api.model.TravelDto
import com.torn.efficient.core.api.model.UserStocksResponseDto
import com.torn.efficient.core.api.model.UserBasicProfileDto
import com.torn.efficient.core.api.model.UserBasicResponseDto
import com.torn.efficient.core.api.model.UserListResponseDto
import com.torn.efficient.core.api.model.UserListRowDto
import com.torn.efficient.core.api.model.UserProfileDto
import com.torn.efficient.core.api.model.UserSearchResponseDto
import com.torn.efficient.core.api.model.UserIconDto
import com.torn.efficient.core.api.model.UserStatusDto
import com.torn.efficient.core.api.model.WorkStatsDto
import com.torn.efficient.core.model.BankInfo
import com.torn.efficient.core.model.BattleStat
import com.torn.efficient.core.model.BattleStats
import com.torn.efficient.core.model.Cooldowns
import com.torn.efficient.core.model.EducationInfo
import com.torn.efficient.core.model.FactionInfo
import com.torn.efficient.core.model.GameRules
import com.torn.efficient.core.model.HofInfo
import com.torn.efficient.core.model.JobInfo
import com.torn.efficient.core.model.OrganizedCrimeInfo
import com.torn.efficient.core.data.mapper.toDetailDomain
import com.torn.efficient.core.data.mapper.toDomain
import com.torn.efficient.core.model.PlayerScout
import com.torn.efficient.core.model.Stock
import com.torn.efficient.core.model.StockDetail
import com.torn.efficient.core.model.StockRange
import com.torn.efficient.core.model.TornEvent
import com.torn.efficient.core.model.TravelInfo
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.core.model.UserStock
import com.torn.efficient.core.model.WarInfo
import com.torn.efficient.core.model.WorkStats
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Torn API **v2** client (multi-select `user` endpoint) — the batching-friendly,
 * read-centric API. Every request is funnelled through a single [RateGovernor].
 *
 * A single `getStatus` call requests every user block the status screen needs
 * (`basic,bars,travel,job,money,jobpoints,workstats,cooldowns,education,
 * battlestats,organizedcrimes,faction,hof`) and maps the response back to
 * [UserStatus]. Bar **caps** come from the live API (`bars.*.maximum`, chain
 * `max`) — the real values depend on level, donator status, property and
 * modifiers — so [GameRules] figures are only a fallback when the API omits a
 * bar. Regen is derived from each bar's `interval/increment` (seconds per point)
 * with [GameRules] as a fallback.
 *
 * Ranked-war state and education course names live behind separate endpoints;
 * [StatusRepository][com.torn.efficient.core.data.repo.StatusRepository]
 * orchestrates those two optional calls and merges them into the snapshot.
 *
 * The API key is read lazily from [keyProvider] so a key change takes effect
 * without rebuilding the client. The key is never logged or persisted here.
 */
class TornApiV2(
    private val keyProvider: suspend () -> String?,
    private val governor: RateGovernor,
    private val scope: CoroutineScope,
    private val client: HttpClient = TornHttp.client(),
) : TornApi {

    /** Course id → name; the reference list is static, so one fetch per process is enough. */
    @Volatile
    private var educationCourseNames: Map<Int, String>? = null

    /**
     * Whether the merged faction multi-select shape parses. `null` = untested,
     * `true` = works, `false` = use the per-selection fallback for this session.
     */
    @Volatile
    private var factionBundleMergeWorks: Boolean? = null

    override suspend fun getStatus(): UserStatus = governor.call(ApiPriority.USER, key = "status") {
        val json = request(
            path = "user",
            parameters = mapOf(
                "selections" to STATUS_SELECTIONS,
                "comment" to "torn-efficient",
            ),
        )
        val dto = TornJson.decodeFromString<UserStatusDto>(json)
        dto.toDomain()
    }

    override suspend fun getRankedWar(factionId: Long): WarInfo? =
        governor.call(ApiPriority.COOLDOWN, key = "rankedwar:$factionId") {
            val json = request(
                path = "faction",
                parameters = mapOf(
                    "selections" to "rankedwars",
                    "comment" to "torn-efficient",
                ),
            )
            val dto = TornJson.decodeFromString<RankedWarsDto>(json)
            // `end == 0` means running or scheduled; finished wars are history.
            dto.rankedwars.orEmpty()
                .filter { (it.end ?: 0L) == 0L }
                .minByOrNull { it.start ?: Long.MAX_VALUE }
                ?.toWarInfo(factionId)
        }

    override suspend fun getFactionWarBundle(
        factionId: Long?,
        own: Boolean,
    ): FactionWarBundleDto {
        // Once the merged multi-select shape has failed to parse, skip it for
        // the rest of the session and go straight to per-selection calls.
        if (factionBundleMergeWorks == false) return loadFallbackBundle(factionId, own)

        val selections = if (own) {
            "rankedwars,members,chain,basic"
        } else {
            "members,chain,basic"
        }
        val priority = if (own) ApiPriority.COOLDOWN else ApiPriority.BACKGROUND
        val key = if (own) "faction:own:${factionId ?: 0}" else "faction:enemy:${factionId ?: 0}"
        val merged = governor.call(priority, key = key) {
            val params = buildMap {
                if (factionId != null) put("id", factionId.toString())
                put("selections", selections)
                put("comment", "torn-efficient")
            }
            val json = request("faction", params)
            TornJson.decodeFromString<FactionWarBundleDto>(json)
        }
        if (merged.basic != null || merged.members != null || merged.chain != null) {
            factionBundleMergeWorks = true
            return merged
        }
        // A silent Torn shape change must never be swallowed: log once and fall
        // back to the documented per-selection endpoints.
        if (factionBundleMergeWorks == null) {
            Log.w(TAG, "Merged faction multi-select did not parse; using per-selection fallback")
        }
        factionBundleMergeWorks = false
        return loadFallbackBundle(factionId, own)
    }

    /** Three/four governed calls; only used when the merged shape is unusable. */
    private suspend fun loadFallbackBundle(
        factionId: Long?,
        own: Boolean,
    ): FactionWarBundleDto {
        if (factionId == null) return FactionWarBundleDto()
        val basic = factionSelection(factionId, "basic").basic
        val members = factionSelection(factionId, "members").members
        val chain = factionSelection(factionId, "chain").chain
        val wars = if (own) factionSelection(factionId, "rankedwars").rankedwars else null
        return FactionWarBundleDto(
            basic = basic,
            members = members,
            chain = chain,
            rankedwars = wars,
        )
    }

    private suspend fun factionSelection(factionId: Long, selection: String): FactionWarBundleDto =
        governor.call(ApiPriority.BACKGROUND, key = "faction:$factionId:$selection") {
            val json = request(
                path = "faction/$factionId/$selection",
                parameters = mapOf("comment" to "torn-efficient"),
            )
            TornJson.decodeFromString<FactionWarBundleDto>(json)
        }

    override suspend fun getPlayerProfile(playerId: Long): PlayerScout? =
        governor.call(ApiPriority.USER, key = "profile:$playerId") {
            val json = request(
                path = "user/$playerId/profile",
                parameters = mapOf("comment" to "torn-efficient"),
            )
            val dto = TornJson.decodeFromString<UserProfileDto>(json)
            dto.profile?.toPlayerScout(playerId)
        }

    override suspend fun getEducationCourseNames(): Map<Int, String> {
        educationCourseNames?.let { return it }
        return governor.call(ApiPriority.BACKGROUND, key = "education:courses") {
            educationCourseNames ?: run {
                val json = request("torn/education", mapOf("comment" to "torn-efficient"))
                val dto = TornJson.decodeFromString<EducationCoursesDto>(json)
                val names = dto.education.orEmpty()
                    .flatMap { it.courses.orEmpty() }
                    .mapNotNull { course ->
                        val id = course.id ?: return@mapNotNull null
                        val name = course.name ?: return@mapNotNull null
                        id to name
                    }
                    .toMap()
                if (names.isNotEmpty()) educationCourseNames = names
                names
            }
        }
    }

    override suspend fun getUnseenEventCount(): Int =
        governor.call(ApiPriority.USER, key = "newevents") {
            val params = buildMap {
                put("selections", "events")
                put("comment", "torn-efficient")
                put("striptags", "true")
            }
            val json = request("user/newevents", params)
            val dto = TornJson.decodeFromString<EventsDto>(json)
            dto.events.orEmpty().size
        }

    override suspend fun getEvents(from: Long?, limit: Int): List<TornEvent> =
        governor.call(ApiPriority.USER, key = "events:$from:$limit") {
            val params = buildMap {
                put("selections", "events")
                put("limit", limit.toString())
                put("comment", "torn-efficient")
                // Plain-text events; the client still defensively cleans cached HTML.
                put("striptags", "true")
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

    // --- chain watcher endpoints ---------------------------------------------

    override suspend fun getFactionChain(factionId: Long, timestamp: Long?): ChainDto? =
        governor.call(ApiPriority.CHAIN, key = "chain:$factionId") {
            val params = mutableMapOf("comment" to "torn-efficient")
            // Cache-bypass: without this the endpoint is cached and a watcher
            // on a short cadence would read a stale chain. The ONLY chain
            // endpoint that takes `timestamp`.
            if (timestamp != null) params["timestamp"] = timestamp.toString()
            val json = request(
                path = "faction/$factionId/chain",
                parameters = params,
            )
            TornJson.decodeFromString<FactionChainResponseDto>(json).chain
        }

    override suspend fun getUserList(cat: String): List<UserListRowDto> =
        governor.call(ApiPriority.USER, key = "userlist:$cat") {
            val json = request(
                path = "user/list",
                parameters = mapOf(
                    "cat" to cat,
                    "comment" to "torn-efficient",
                ),
            )
            TornJson.decodeFromString<UserListResponseDto>(json).list.orEmpty()
        }

    override suspend fun getFactionMembers(factionId: Long): List<FactionMemberDto> =
        governor.call(ApiPriority.USER, key = "factionmembers:$factionId") {
            val json = request(
                path = "faction/$factionId/members",
                parameters = mapOf("comment" to "torn-efficient"),
            )
            TornJson.decodeFromString<FactionMembersResponseDto>(json).members.orEmpty()
        }

    override suspend fun getFactionSearch(name: String): List<FactionSearchRowDto> =
        governor.call(ApiPriority.USER, key = "factionsearch:${name.lowercase(Locale.ROOT)}") {
            val json = request(
                path = "faction/search",
                parameters = mapOf(
                    "name" to name,
                    "comment" to "torn-efficient",
                ),
            )
            TornJson.decodeFromString<FactionSearchResponseDto>(json).search.orEmpty()
        }

    override suspend fun searchUsers(query: SearchFilters.Query): UserSearchResponseDto =
        governor.call(
            ApiPriority.USER,
            key = "usersearch:${SearchFilters.build(query)}:${query.name.orEmpty()}:${query.offset}:${query.cursor.orEmpty()}",
        ) {
            val params = buildMap {
                if (!query.name.isNullOrBlank()) put("name", query.name)
                val filters = SearchFilters.build(query)
                if (filters.isNotEmpty()) put("filters", filters)
                // Name searches page by offset; nameless searches by cursor
                // (the API ignores offset without a name, plan §2.4).
                if (!query.name.isNullOrBlank() && query.offset > 0) put("offset", query.offset.toString())
                if (query.name.isNullOrBlank() && !query.cursor.isNullOrBlank()) {
                    put("cursor", query.cursor)
                }
                put("comment", "torn-efficient")
            }
            val json = request("user/search", params)
            TornJson.decodeFromString<UserSearchResponseDto>(json)
        }

    override suspend fun getUserBasic(playerId: Long): UserBasicProfileDto? =
        governor.call(ApiPriority.USER, key = "userbasic:$playerId") {
            val json = request(
                path = "user/$playerId/basic",
                parameters = mapOf("comment" to "torn-efficient"),
            )
            TornJson.decodeFromString<UserBasicResponseDto>(json).profile
        }

    // --- stock market endpoints ---------------------------------------------

    override suspend fun getStocks(priority: ApiPriority): List<Stock> =
        governor.call(priority, key = "stocks:all") {
            val json = request(
                path = "torn/stocks",
                parameters = mapOf("comment" to "torn-efficient"),
            )
            val dto = TornJson.decodeFromString<StocksResponseDto>(json)
            dto.toDomain(System.currentTimeMillis())
        }

    override suspend fun getStockDetail(
        stockId: Int,
        range: StockRange,
        priority: ApiPriority,
    ): StockDetail =
        governor.call(priority, key = "stock:$stockId:${range.apiValue}") {
            val json = request(
                path = "torn/$stockId/stocks",
                parameters = mapOf(
                    "cat" to range.apiValue,
                    "comment" to "torn-efficient",
                ),
            )
            val dto = TornJson.decodeFromString<StockDetailResponseDto>(json)
            dto.toDomain(System.currentTimeMillis())
                ?: throw ApiResponseException(0, "Stock $stockId detail response was empty")
        }

    override suspend fun getUserStocks(): List<UserStock> =
        governor.call(ApiPriority.USER, key = "stocks:user") {
            val json = request(
                path = "user/stocks",
                parameters = mapOf("comment" to "torn-efficient"),
            )
            val dto = TornJson.decodeFromString<UserStocksResponseDto>(json)
            dto.toDomain(System.currentTimeMillis())
        }

    // --- internals ---------------------------------------------------------

    private suspend fun request(path: String, parameters: Map<String, String>): String {
        val key = keyProvider() ?: throw InvalidKeyException("No API key configured")
        // Centralized URL construction (SEC-01): the key lives in the query
        // string, so the full URL is a secret — never log it raw.
        val url = TornUrl.build(path, parameters, key)
        val response: HttpResponse = try {
            client.get(url)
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
        TornApiErrors.throwIfApiError(body)
        return body
    }

    /**
     * Wrap transport failures in a [NetworkException] whose message and cause
     * never contain the request URL (SEC-01): Ktor's timeout messages embed
     * the full URL, so the raw throwable is replaced with a redacted copy.
     */
    private fun Throwable.toNetworkException(): NetworkException =
        when (this) {
            is NetworkException -> this
            is HttpRequestTimeoutException ->
                NetworkException("Torn request timed out", TornUrl.redactCause(this))
            else -> NetworkException("Network error contacting Torn", TornUrl.redactCause(this))
        }

    private fun UserStatusDto.toDomain(): UserStatus {
        val profile = profile ?: ProfileDto()
        val bars = bars ?: BarsDto()
        val level = profile.level ?: 1
        val nowMs = System.currentTimeMillis()
        val work = workstats?.toDomain()
        val jobName = job?.name
        val jobInfo = job?.toDomain(
            points = jobName?.let { jobpoints?.jobs?.get(it.lowercase(Locale.ROOT)) },
            workStats = work,
        )
        return UserStatus(
            playerId = profile.id ?: 0L,
            name = profile.name ?: "Unknown",
            level = level,
            // v2 `profile` has no rank field; the closest is the job position.
            rank = jobInfo?.position,
            avatarUrl = profile.image?.takeIf { it.isNotBlank() },
            status = profile.status?.description,
            energy = bars.energy?.current ?: 0,
            nerve = bars.nerve?.current ?: 0,
            health = bars.life?.current ?: 0,
            happy = bars.happy?.current ?: 0,
            money = money?.wallet ?: 0L,
            points = money?.points?.toLong() ?: 0L,
            chain = bars.chain?.current ?: 0,
            maxEnergy = bars.energy?.maximum ?: GameRules.maxEnergy(level),
            maxNerve = bars.nerve?.maximum ?: GameRules.maxNerve(level),
            maxHealth = bars.life?.maximum ?: GameRules.MAX_HEALTH,
            maxHappy = bars.happy?.maximum ?: GameRules.MAX_HAPPY,
            energyRegenChunkSeconds = chunkSecondsForDonator(profile.donator_status),
            nerveSecondsPerPoint = secondsPerPoint(bars.nerve) ?: GameRules.NERVE_REGEN_SECONDS,
            job = jobInfo,
            travel = travel?.toDomain(),
            cooldowns = cooldowns?.toDomain(nowMs),
            education = education?.toDomain(),
            battleStats = battlestats?.toDomain(),
            organizedCrime = organizedcrimes.toDomain(nowMs),
            faction = faction?.toDomain(),
            // Filled by StatusRepository from the separate faction endpoint.
            war = null,
            bank = money?.city_bank?.toDomain(),
            hof = hof?.toDomain(),
            addictionPercent = parseAddictionPercent(icons),
            lastUpdated = nowMs,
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

    /**
     * Seconds between energy regen chunks (issue #92): fixed by donator
     * status — donators recover [GameRules.ENERGY_REGEN_CHUNK] energy every
     * 10 minutes, everyone else every 15 minutes. Torn adds the chunk in one
     * go, never point by point. The bar's own `interval`/`increment` is
     * deliberately not used here; Torn's published rule is the source of truth.
     */
    private fun chunkSecondsForDonator(donatorStatus: String?): Int {
        val isDonator = donatorStatus.equals("Donator", ignoreCase = true) ||
            donatorStatus.equals("Subscriber", ignoreCase = true)
        return if (isDonator) {
            GameRules.ENERGY_REGEN_CHUNK_SECONDS_DONATOR
        } else {
            GameRules.ENERGY_REGEN_CHUNK_SECONDS_FREE
        }
    }

    private fun JobDto.toDomain(points: Int?, workStats: WorkStats?): JobInfo? {
        val name = name ?: return null
        return JobInfo(name = name, position = position, points = points, workStats = workStats)
    }

    private fun WorkStatsDto.toDomain(): WorkStats? {
        val endurance = endurance ?: return null
        val intelligence = intelligence ?: return null
        val manualLabor = manual_labor ?: return null
        return WorkStats(
            endurance = endurance,
            intelligence = intelligence,
            manualLabor = manualLabor,
            total = total ?: (endurance + intelligence + manualLabor),
        )
    }

    /** `cooldowns.*` are seconds remaining — convert to epoch seconds for the UI. */
    private fun CooldownsDto.toDomain(nowMs: Long): Cooldowns {
        val nowSeconds = nowMs / 1000L
        fun until(remaining: Long?): Long? =
            remaining?.takeIf { it > 0 }?.let { nowSeconds + it }
        return Cooldowns(
            drugUntil = until(drug),
            medicalUntil = until(medical),
            boosterUntil = until(booster),
        )
    }

    private fun EducationDto.toDomain(): EducationInfo? {
        val current = current ?: return null
        val id = current.id ?: return null
        return EducationInfo(
            courseId = id,
            courseName = null, // resolved by the repository from `v2/torn/education`
            until = current.until?.takeIf { it > 0 },
        )
    }

    private fun BattleStatsDto.toDomain(): BattleStats? {
        val strength = strength ?: return null
        val defense = defense ?: return null
        val speed = speed ?: return null
        val dexterity = dexterity ?: return null
        return BattleStats(
            strength = strength.toStat(),
            defense = defense.toStat(),
            speed = speed.toStat(),
            dexterity = dexterity.toStat(),
            total = total ?: 0L,
        )
    }

    private fun BattleStatDto.toStat(): BattleStat =
        BattleStat(value = value ?: 0L, modifier = modifier?.toInt() ?: 0)

    /**
     * Pick the most relevant organized crime: the soonest planned/ready one,
     * else the soonest-expiring recruiting one. Completed/expired crimes are ignored.
     */
    private fun List<OrganizedCrimeDto>?.toDomain(nowMs: Long): OrganizedCrimeInfo? {
        val best = orEmpty()
            .filter { it.name != null && it.status != "Completed" }
            .filter { it.expired_at == null || it.expired_at * 1000L > nowMs }
            .minByOrNull { it.ready_at ?: it.expired_at ?: Long.MAX_VALUE }
            ?: return null
        return OrganizedCrimeInfo(
            name = best.name ?: return null,
            difficulty = best.difficulty ?: 0,
            status = best.status ?: "Unknown",
            readyAt = best.ready_at?.takeIf { it > 0 },
            expiresAt = best.expired_at?.takeIf { it > 0 },
        )
    }

    private fun FactionDto.toDomain(): FactionInfo? {
        val id = id ?: return null
        val name = name ?: return null
        return FactionInfo(id = id, name = name, tag = tag, position = position)
    }

    private fun CityBankDto.toDomain(): BankInfo? {
        val amount = amount ?: return null
        if (amount <= 0) return null
        return BankInfo(
            amount = amount,
            profit = profit ?: 0L,
            until = until?.takeIf { it > 0 },
            interestRate = interest_rate,
        )
    }

    private fun HofDto.toDomain(): HofInfo? {
        val attacks = attacks?.value ?: return null
        return HofInfo(
            attacks = attacks,
            defends = defends?.value ?: 0L,
            battleStatsPosition = battle_stats?.rank?.takeIf { it > 0 },
            rankPosition = rank?.rank?.takeIf { it > 0 },
            levelPosition = level?.rank?.takeIf { it > 0 },
        )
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
        private const val TAG = "TornApiV2"

        /** Every `user` selection the status screen renders, in one request. */
        internal const val STATUS_SELECTIONS =
            "basic,bars,travel,job,money,jobpoints,workstats,cooldowns," +
                "education,battlestats,organizedcrimes,faction,hof,profile,icons"
    }
}

private val ADDICTION_RANGE = Regex("""(\d+(?:\.\d+)?)\s*-\s*(\d+(?:\.\d+)?)\s*%""")
// The trailing lookahead rejects open-ended tiers ("30%+"): a "+" means the
// value is a floor of a tier, not an exact percentage.
private val ADDICTION_EXACT = Regex("""(\d+(?:\.\d+)?)\s*%(?!\s*\+)""")

/**
 * The drug-addiction percentage from the `icons` selection (issue #107).
 *
 * Torn surfaces addiction as the brain icon; the game shows its exact
 * percentage in the icon tooltip ("Your battle stats in combat are slightly
 * reduced (5%)"), which the API exposes as the icon's `description`. The
 * description is checked first, then the title. A text that only contains a
 * tier range ("(1-4%)" … "(30%+)") is **not** an exact value and yields null
 * — the pill stays hidden rather than showing an invented number. Icons
 * unrelated to addiction are ignored; `null` icons (selection not granted)
 * also yield null.
 */
internal fun parseAddictionPercent(icons: List<UserIconDto>?): Int? {
    val icon = icons?.firstOrNull {
        it.title?.contains("addiction", ignoreCase = true) == true ||
            it.description?.contains("addiction", ignoreCase = true) == true
    } ?: return null
    for (text in listOfNotNull(icon.description, icon.title)) {
        if (ADDICTION_RANGE.containsMatchIn(text)) return null // tier range, not exact
        val exact = ADDICTION_EXACT.find(text) ?: continue
        return exact.groupValues[1].toDouble().roundToInt()
    }
    return null
}
