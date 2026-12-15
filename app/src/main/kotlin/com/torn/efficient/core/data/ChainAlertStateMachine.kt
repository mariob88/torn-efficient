package com.torn.efficient.core.data

import com.torn.efficient.core.api.model.ChainDto

/** Alert thresholds the watcher arms (plan §5.5): 1:30 / 1:00 / 0:30 remaining, plus chain end. */
enum class ChainThreshold { T90, T60, T30, ENDED;

    companion object {
        /** Bit position of each threshold, used by the fired-mask in prefs. */
        fun maskOf(threshold: ChainThreshold): Int = 1 shl threshold.ordinal
    }
}

/**
 * Pure, Android-free state machine for the chain watcher (plan §5.5).
 *
 * Given the previous persisted snapshot and a fresh API reading, it decides:
 *  - which threshold notifications must fire ([AlertDecision.fired]),
 *  - when the next threshold alarms should be armed ([AlertDecision.alarmAtSeconds]),
 *  - whether the chain just ended, and whether it was completed or dropped.
 *
 * It is a pure function of (previous, current) so every branch is unit-testable
 * without Android, clocks or the network.
 */
object ChainAlertStateMachine {

    /** A fresh chain reading, normalised from the API DTO. */
    data class Reading(
        val chainId: Long,
        val current: Int = 0,
        val max: Int = 0,
        /** Torn's remaining-seconds field. 0 with current > 0 means replica lag (UNKNOWN). */
        val timeout: Int = 0,
        /** Epoch seconds when the chain resets (cooldown end). 0 = none. */
        val cooldown: Long = 0,
    ) {
        companion object {
            fun from(dto: ChainDto): Reading = Reading(
                chainId = (dto.id ?: 0).toLong(),
                current = dto.current ?: 0,
                max = dto.max ?: 0,
                timeout = dto.timeout ?: 0,
                cooldown = (dto.cooldown ?: 0).toLong(),
            )
        }
    }

    /** The watcher's persisted memory: last reading + which thresholds already fired. */
    data class Memory(
        val lastReading: Reading? = null,
        val firedMask: Int = 0,
        /** Consecutive readings where the chain went away (ENDED needs 2). */
        val consecutiveEnded: Int = 0,
        /** The current chain reached its max (completed, not dropped). */
        val peakReached: Boolean = false,
        /** Chain id of the last chain that ended (diagnostics / relink UX). */
        val lastEndedChainId: Long = 0,
    )

    enum class ChainPhase { RUNNING, LAGGING, NO_CHAIN, ON_COOLDOWN, UNKNOWN }

    data class AlertDecision(
        /** Thresholds to notify about right now (already-confirmed ones are excluded by the caller). */
        val fired: Set<ChainThreshold>,
        /**
         * Elapsed-realtime offset (ms from the snapshot fetch) at which the next
         * threshold alarms should fire, or null when no alarm should be armed
         * (idle chain, lagging, or every threshold already fired).
         */
        val nextAlarmAtElapsed: Long?,
        val phase: ChainPhase,
        /** True when this reading is the 2nd consecutive one that ended the chain. */
        val chainEnded: Boolean,
        /** True when the ended chain had reached its max (completed, not dropped). */
        val chainCompleted: Boolean,
        /** Updated memory to persist. */
        val memory: Memory,
    )

    fun phaseOf(reading: Reading, nowSeconds: Long): ChainPhase = when {
        reading.current > 0 && reading.timeout > 0 -> ChainPhase.RUNNING
        reading.current > 0 -> ChainPhase.LAGGING
        reading.cooldown > nowSeconds -> ChainPhase.ON_COOLDOWN
        else -> ChainPhase.NO_CHAIN
    }

    /**
     * Advance the state machine with a fresh reading.
     *
     * @param nowSeconds current epoch seconds (wall clock; only used to classify cooldown)
     * @param nowElapsed current `SystemClock.elapsedRealtime()` (drives alarm scheduling)
     */
    fun onReading(
        memory: Memory,
        reading: Reading,
        nowSeconds: Long,
        nowElapsed: Long,
    ): AlertDecision {
        // A brand-new chain resets the fired set and the peak flag (plan §5.5).
        // NOTE: the idle placeholder shape carries `id = 0`, so a chain ending
        // (live id X → idle id 0) must NOT be treated as "new chain" for the
        // fired mask / peak — otherwise the ENDED bookkeeping loses its past.
        val chainChanged = reading.chainId != 0L && memory.lastReading?.chainId != reading.chainId
        val baseFired = if (chainChanged) 0 else memory.firedMask
        var firedMask = baseFired
        var peakReached = if (chainChanged) false else memory.peakReached
        val fired = mutableSetOf<ChainThreshold>()

        // Peak tracking feeds the completed-vs-dropped split at ENDED time.
        if (reading.max > 0 && reading.current >= reading.max) peakReached = true

        val phase = phaseOf(reading, nowSeconds)
        var nextAlarmAtElapsed: Long? = null
        var chainEnded = false
        var chainCompleted = false
        var lastEndedChainId = memory.lastEndedChainId
        var consecutiveEnded = memory.consecutiveEnded

        when (phase) {
            ChainPhase.RUNNING -> {
                consecutiveEnded = 0
                // Fire every unfired threshold whose alarm time has already
                // arrived: `timeout <= secs` means the countdown reached the
                // threshold. The cache-bypassing poll at the alarm time is
                // itself the §5.5 confirm — no extra request.
                val offsets = listOf(
                    ChainThreshold.T90 to 90,
                    ChainThreshold.T60 to 60,
                    ChainThreshold.T30 to 30,
                )
                for ((threshold, secs) in offsets) {
                    if (reading.timeout <= secs && firedMask and ChainThreshold.maskOf(threshold) == 0) {
                        fired += threshold
                        firedMask = firedMask or ChainThreshold.maskOf(threshold)
                    }
                }
                // Arm the next unfired threshold alarm (timeout > secs → future).
                // A faction hit resetting the timer is absorbed: the fired mask
                // keeps the thresholds down and the confirm poll re-derives the
                // next alarm from the fresh snapshot.
                val upcoming = offsets
                    .filter { (threshold, _) -> firedMask and ChainThreshold.maskOf(threshold) == 0 }
                    .map { (threshold, secs) -> threshold to (reading.timeout - secs) * 1000L }
                    .filter { (_, ms) -> ms > 0 }
                    .minByOrNull { (_, ms) -> ms }
                nextAlarmAtElapsed = upcoming?.let { nowElapsed + it.second }
            }

            ChainPhase.LAGGING -> {
                // Replica lag (timeout == 0 with a live chain): UNKNOWN — no alert,
                // no alarm scheduling. Keep the fired mask so a later RUNNING reading
                // doesn't re-fire thresholds that already fired for this chain id.
                consecutiveEnded = 0
            }

            ChainPhase.NO_CHAIN, ChainPhase.ON_COOLDOWN -> {
                val previous = memory.lastReading
                // The idle placeholder has `id = 0`, so id equality can't link a
                // gone reading to the chain that was running — rely on the
                // previous reading having a live chain instead.
                val previousWasRunning = previous != null && previous.current > 0
                if (previousWasRunning || memory.consecutiveEnded > 0) consecutiveEnded += 1 else consecutiveEnded = 0
                if (previousWasRunning && memory.consecutiveEnded == 0) {
                    // First gone reading after a live chain: remember its id.
                    lastEndedChainId = previous?.chainId ?: 0L
                }
                if (consecutiveEnded >= 2) {
                    chainEnded = true
                    chainCompleted = peakReached
                    if (firedMask and ChainThreshold.maskOf(ChainThreshold.ENDED) == 0) {
                        fired += ChainThreshold.ENDED
                        firedMask = firedMask or ChainThreshold.maskOf(ChainThreshold.ENDED)
                    }
                }
            }

            ChainPhase.UNKNOWN -> Unit
        }

        val memory2 = Memory(
            lastReading = reading,
            firedMask = firedMask,
            consecutiveEnded = consecutiveEnded,
            peakReached = peakReached,
            lastEndedChainId = lastEndedChainId,
        )
        return AlertDecision(
            fired = fired,
            nextAlarmAtElapsed = nextAlarmAtElapsed,
            phase = phase,
            chainEnded = chainEnded,
            chainCompleted = chainCompleted,
            memory = memory2,
        )
    }
}