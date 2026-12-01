package com.torn.efficient.core.data.mapper

import com.torn.efficient.core.data.db.EventEntity
import com.torn.efficient.core.data.db.StatusEntity
import com.torn.efficient.core.model.JobInfo
import com.torn.efficient.core.model.TornEvent
import com.torn.efficient.core.model.TravelInfo
import com.torn.efficient.core.model.UserStatus

internal fun StatusEntity.toDomain(): UserStatus = UserStatus(
    playerId = playerId,
    name = name,
    level = level,
    rank = rank,
    status = status,
    energy = energy,
    nerve = nerve,
    health = health,
    happy = happy,
    money = money,
    chain = chain,
    maxEnergy = maxEnergy,
    maxNerve = maxNerve,
    job = if (jobName != null || jobRemainingSeconds != null) JobInfo(
        name = jobName,
        startedAt = jobStartedAt,
        remainingSeconds = jobRemainingSeconds,
    ) else null,
    travel = if (travelDestination != null || travelDeparted != null || travelArrived != null) TravelInfo(
        destination = travelDestination,
        departed = travelDeparted,
        arrived = travelArrived,
    ) else null,
    lastUpdated = lastUpdated,
)

internal fun UserStatus.toEntity(): StatusEntity = StatusEntity(
    playerId = playerId,
    name = name,
    level = level,
    rank = rank,
    status = status,
    energy = energy,
    nerve = nerve,
    health = health,
    happy = happy,
    money = money,
    chain = chain,
    maxEnergy = maxEnergy,
    maxNerve = maxNerve,
    jobName = job?.name,
    jobStartedAt = job?.startedAt,
    jobRemainingSeconds = job?.remainingSeconds,
    travelDestination = travel?.destination,
    travelDeparted = travel?.departed,
    travelArrived = travel?.arrived,
    lastUpdated = lastUpdated,
)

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