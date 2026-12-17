package com.torn.efficient.core.data.mapper

import com.torn.efficient.core.api.TornJson
import com.torn.efficient.core.data.db.EventEntity
import com.torn.efficient.core.data.db.StatusEntity
import com.torn.efficient.core.model.BankInfo
import com.torn.efficient.core.model.BattleStat
import com.torn.efficient.core.model.BattleStats
import com.torn.efficient.core.model.Cooldowns
import com.torn.efficient.core.model.EducationInfo
import com.torn.efficient.core.model.FactionInfo
import com.torn.efficient.core.model.HofInfo
import com.torn.efficient.core.model.JobInfo
import com.torn.efficient.core.model.OrganizedCrimeInfo
import com.torn.efficient.core.model.TornEvent
import com.torn.efficient.core.model.TravelInfo
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.core.model.WarInfo
import com.torn.efficient.core.model.WorkStats
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

internal fun StatusEntity.toDomain(): UserStatus = UserStatus(
    playerId = playerId,
    name = name,
    level = level,
    rank = rank,
    avatarUrl = profileImageUrl,
    status = status,
    energy = energy,
    nerve = nerve,
    health = health,
    happy = happy,
    money = money,
    points = points,
    chain = chain,
    maxEnergy = maxEnergy,
    maxNerve = maxNerve,
    maxHealth = maxHealth,
    maxHappy = maxHappy,
    energyRegenChunkSeconds = energyRegenChunkSeconds,
    nerveSecondsPerPoint = nerveSecondsPerPoint,
    addictionPercent = addictionPercent,
    job = toJobInfo(),
    travel = if (travelDestination != null || travelDeparted != null || travelArrived != null) TravelInfo(
        destination = travelDestination,
        departed = travelDeparted,
        arrived = travelArrived,
    ) else null,
    cooldowns = if (drugUntil != null || medicalUntil != null || boosterUntil != null) Cooldowns(
        drugUntil = drugUntil,
        medicalUntil = medicalUntil,
        boosterUntil = boosterUntil,
    ) else null,
    education = if (educationCourseId != null || educationUntil != null) EducationInfo(
        courseId = educationCourseId,
        courseName = educationCourseName,
        until = educationUntil,
    ) else null,
    battleStats = toBattleStats(),
    organizedCrime = if (ocName != null) OrganizedCrimeInfo(
        name = ocName,
        difficulty = ocDifficulty ?: 0,
        status = ocStatus ?: "",
        readyAt = ocReadyAt,
        expiresAt = ocExpiresAt,
    ) else null,
    faction = if (factionId != null && factionName != null) FactionInfo(
        id = factionId,
        name = factionName,
        tag = factionTag,
        position = factionPosition,
    ) else null,
    war = if (warId != null || warOpponent != null || warOpponentId != null || warMode != null || warStart != null) WarInfo(
        opponentName = warOpponent,
        mode = warMode,
        ourScore = warOurScore ?: 0L,
        theirScore = warTheirScore ?: 0L,
        target = warTarget,
        start = warStart,
        end = warEnd,
        warId = warId,
        opponentId = warOpponentId,
        opponentTag = warOpponentTag,
        rules = warRules?.decodeRules().orEmpty(),
        ourChain = warOurChain,
        theirChain = warTheirChain,
        winnerId = warWinnerId,
    ) else null,
    bank = if (bankAmount != null) BankInfo(
        amount = bankAmount,
        profit = bankProfit ?: 0L,
        until = bankUntil,
        interestRate = bankRate,
    ) else null,
    hof = if (hofAttacks != null || hofDefends != null) HofInfo(
        attacks = hofAttacks ?: 0L,
        defends = hofDefends ?: 0L,
        battleStatsPosition = hofBattleStatsPosition,
        rankPosition = hofRankPosition,
        levelPosition = hofLevelPosition,
    ) else null,
    lastUpdated = lastUpdated,
)

private fun StatusEntity.toJobInfo(): JobInfo? {
    if (jobName == null && jobPosition == null && jobPoints == null && workTotal == null) return null
    val stats = if (workEndurance != null || workIntelligence != null || workManualLabor != null || workTotal != null) {
        WorkStats(
            endurance = workEndurance ?: 0,
            intelligence = workIntelligence ?: 0,
            manualLabor = workManualLabor ?: 0,
            total = workTotal ?: ((workEndurance ?: 0) + (workIntelligence ?: 0) + (workManualLabor ?: 0)),
        )
    } else {
        null
    }
    return JobInfo(name = jobName, position = jobPosition, points = jobPoints, workStats = stats)
}

private fun StatusEntity.toBattleStats(): BattleStats? {
    val strength = battleStrength ?: return null
    val defense = battleDefense ?: return null
    val speed = battleSpeed ?: return null
    val dexterity = battleDexterity ?: return null
    return BattleStats(
        strength = BattleStat(strength, battleStrengthModifier ?: 0),
        defense = BattleStat(defense, battleDefenseModifier ?: 0),
        speed = BattleStat(speed, battleSpeedModifier ?: 0),
        dexterity = BattleStat(dexterity, battleDexterityModifier ?: 0),
        total = battleTotal ?: (strength + defense + speed + dexterity),
    )
}

internal fun UserStatus.toEntity(): StatusEntity = StatusEntity(
    playerId = playerId,
    name = name,
    level = level,
    rank = rank,
    profileImageUrl = avatarUrl,
    status = status,
    energy = energy,
    nerve = nerve,
    health = health,
    happy = happy,
    money = money,
    points = points,
    chain = chain,
    maxEnergy = maxEnergy,
    maxNerve = maxNerve,
    maxHealth = maxHealth,
    maxHappy = maxHappy,
    energyRegenChunkSeconds = energyRegenChunkSeconds,
    nerveSecondsPerPoint = nerveSecondsPerPoint,
    addictionPercent = addictionPercent,
    jobName = job?.name,
    jobPosition = job?.position,
    jobPoints = job?.points,
    workEndurance = job?.workStats?.endurance,
    workIntelligence = job?.workStats?.intelligence,
    workManualLabor = job?.workStats?.manualLabor,
    workTotal = job?.workStats?.total,
    travelDestination = travel?.destination,
    travelDeparted = travel?.departed,
    travelArrived = travel?.arrived,
    drugUntil = cooldowns?.drugUntil,
    medicalUntil = cooldowns?.medicalUntil,
    boosterUntil = cooldowns?.boosterUntil,
    educationCourseId = education?.courseId,
    educationCourseName = education?.courseName,
    educationUntil = education?.until,
    battleStrength = battleStats?.strength?.value,
    battleStrengthModifier = battleStats?.strength?.modifier,
    battleDefense = battleStats?.defense?.value,
    battleDefenseModifier = battleStats?.defense?.modifier,
    battleSpeed = battleStats?.speed?.value,
    battleSpeedModifier = battleStats?.speed?.modifier,
    battleDexterity = battleStats?.dexterity?.value,
    battleDexterityModifier = battleStats?.dexterity?.modifier,
    battleTotal = battleStats?.total,
    ocName = organizedCrime?.name,
    ocDifficulty = organizedCrime?.difficulty,
    ocStatus = organizedCrime?.status,
    ocReadyAt = organizedCrime?.readyAt,
    ocExpiresAt = organizedCrime?.expiresAt,
    factionId = faction?.id,
    factionName = faction?.name,
    factionTag = faction?.tag,
    factionPosition = faction?.position,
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
    warRules = war?.rules?.takeIf { it.isNotEmpty() }?.encodeRules(),
    warOurChain = war?.ourChain ?: 0,
    warTheirChain = war?.theirChain ?: 0,
    warWinnerId = war?.winnerId,
    bankAmount = bank?.amount,
    bankProfit = bank?.profit,
    bankUntil = bank?.until,
    bankRate = bank?.interestRate,
    hofAttacks = hof?.attacks,
    hofDefends = hof?.defends,
    hofBattleStatsPosition = hof?.battleStatsPosition,
    hofRankPosition = hof?.rankPosition,
    hofLevelPosition = hof?.levelPosition,
    lastUpdated = lastUpdated,
)

/** JSON-encode the war template rules into the single text column. */
private fun List<String>.encodeRules(): String =
    TornJson.encodeToString(ListSerializer(String.serializer()), this)

/** Decode the rules column; a corrupt value degrades to an empty list. */
private fun String.decodeRules(): List<String> =
    runCatching {
        TornJson.decodeFromString(ListSerializer(String.serializer()), this)
    }.getOrDefault(emptyList())

internal fun EventEntity.toDomain(): TornEvent = TornEvent(
    id = id,
    text = text,
    timestamp = timestamp,
    data = data,
)

internal fun TornEvent.toEntity(): EventEntity = EventEntity(
    id = id,
    text = text,
    timestamp = timestamp,
    data = data,
)
