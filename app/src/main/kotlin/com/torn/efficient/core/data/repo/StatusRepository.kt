package com.torn.efficient.core.data.repo

import com.torn.efficient.core.api.TornApi
import com.torn.efficient.core.api.TornJson
import com.torn.efficient.core.data.db.StatusDao
import com.torn.efficient.core.data.mapper.toDomain
import com.torn.efficient.core.data.mapper.toEntity
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.core.model.WarInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/**
 * Cache is the source of truth for the UI (pitfall rule #1/#5): screens observe
 * Room and render instantly; [refresh] updates the cache in the background.
 *
 * A refresh makes one combined `user` call, then two optional enrichment calls:
 * the faction's ranked war (needs a faction id) and the education course name
 * (needs a course id). Both are best-effort — a missing selection or a failed
 * call leaves those cards hidden instead of failing the whole snapshot.
 */
class StatusRepository(
    private val api: TornApi,
    private val dao: StatusDao,
) {
    fun observe(): Flow<UserStatus?> = dao.observe().map { it?.toDomain() }

    suspend fun current(): UserStatus? = dao.get()?.toDomain()

    /**
     * Write the cheap war snapshot back into the status cache without another
     * `user` call. Used by the war window's poll so the card behind it stays in
     * sync. A null [war] clears the war columns.
     */
    suspend fun updateWar(war: WarInfo?) {
        val current = dao.get() ?: return
        dao.upsert(
            current.copy(
                warOpponent = war?.opponentName,
                warMode = war?.mode,
                warOurScore = war?.ourScore,
                warTheirScore = war?.theirScore,
                warTarget = war?.target,
                warStart = war?.start,
                warEnd = war?.end,
                warId = war?.warId,
                warOpponentId = war?.opponentId,
                warOpponentTag = war?.opponentTag,
                warRules = war?.rules?.takeIf { it.isNotEmpty() }
                    ?.let { TornJson.encodeToString(ListSerializer(String.serializer()), it) },
                warOurChain = war?.ourChain ?: 0,
                warTheirChain = war?.theirChain ?: 0,
                warWinnerId = war?.winnerId,
            ),
        )
    }

    /** Fetch a fresh snapshot and write through to cache. */
    suspend fun refresh(): Result<UserStatus> = runCatching {
        val base = api.getStatus()
        // On a cold start, render the core snapshot immediately: enrichment
        // (war, education name) costs extra calls and must not delay first paint.
        // Warm refreshes keep the previous cache visible until enrichment lands.
        if (dao.get() == null) dao.upsert(base.toEntity())
        val status = enrich(base)
        dao.upsert(status.toEntity())
        status
    }

    private suspend fun enrich(status: UserStatus): UserStatus {
        val war = status.faction?.id?.let { factionId ->
            runCatching { api.getRankedWar(factionId) }.getOrNull()
        }
        val courseName = status.education?.courseId?.let { courseId ->
            runCatching { api.getEducationCourseNames()[courseId] }.getOrNull()
        }
        return status.copy(
            war = war,
            education = status.education?.copy(courseName = courseName),
        )
    }
}
