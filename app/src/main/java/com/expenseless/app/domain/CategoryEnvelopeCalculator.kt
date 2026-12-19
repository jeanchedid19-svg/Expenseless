package com.expenseless.app.domain

import com.expenseless.app.data.CategoryEnvelopeEntity
import com.expenseless.app.data.EnvelopeCycleSnapshotEntity
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.round

enum class EnvelopeHealth {
    SAFE,      // < 75%
    CAUTION,   // 75% - 99%
    OVER       // >= 100%
}

data class EnvelopeStatus(
    val envelope: CategoryEnvelopeEntity,
    val spentInCycle: Double,
    val effectiveCap: Double,
    val remaining: Double,
    val utilizationPercent: Double,
    val suggestedMonthlyContribution: Double?,
    val health: EnvelopeHealth
)

/**
 * Pure Kotlin calculator for category envelopes, cycle rollover, and sinking funds (v3.1.0).
 */
object CategoryEnvelopeCalculator {

    fun computeStatus(
        envelope: CategoryEnvelopeEntity,
        spentInCycle: Double,
        todayEpochDay: Long
    ): EnvelopeStatus {
        val opening = when (envelope.rolloverMode) {
            "RESET_MONTHLY" -> 0.0
            else -> envelope.currentBalanceCarryover
        }
        val effectiveCap = round2((envelope.monthlyCap + opening).coerceAtLeast(0.0))
        val remaining = round2(effectiveCap - spentInCycle)
        val utilization = if (effectiveCap > 0.0) {
            round2((spentInCycle / effectiveCap) * 100.0)
        } else if (spentInCycle > 0.0) {
            100.0
        } else {
            0.0
        }
        val health = when {
            utilization >= 100.0 -> EnvelopeHealth.OVER
            utilization >= 75.0 -> EnvelopeHealth.CAUTION
            else -> EnvelopeHealth.SAFE
        }
        val suggested = if (
            envelope.rolloverMode == "SINKING_FUND" &&
            envelope.sinkingTargetAmount != null &&
            envelope.sinkingTargetDateEpochDay != null
        ) {
            val remainingDays = max(1L, envelope.sinkingTargetDateEpochDay - todayEpochDay)
            val remainingCycles = max(1.0, ceil(remainingDays / 30.0))
            val gap = (envelope.sinkingTargetAmount - envelope.currentBalanceCarryover).coerceAtLeast(0.0)
            round2(gap / remainingCycles)
        } else {
            null
        }

        return EnvelopeStatus(
            envelope = envelope,
            spentInCycle = round2(spentInCycle),
            effectiveCap = effectiveCap,
            remaining = remaining,
            utilizationPercent = utilization,
            suggestedMonthlyContribution = suggested,
            health = health
        )
    }

    fun computeClosingCarryover(
        envelope: CategoryEnvelopeEntity,
        spentInCycle: Double
    ): Double {
        val raw = when (envelope.rolloverMode) {
            "RESET_MONTHLY" -> 0.0
            "ROLLOVER_SURPLUS" -> (envelope.currentBalanceCarryover + envelope.monthlyCap - spentInCycle).coerceAtLeast(0.0)
            "ROLLOVER_BOTH" -> envelope.currentBalanceCarryover + envelope.monthlyCap - spentInCycle
            "SINKING_FUND" -> (envelope.currentBalanceCarryover + envelope.monthlyCap - spentInCycle).coerceAtLeast(0.0)
            else -> 0.0
        }
        val capped = if (envelope.rolloverCap != null && raw > envelope.rolloverCap) {
            envelope.rolloverCap
        } else {
            raw
        }
        return round2(capped)
    }

    fun buildCycleSnapshot(
        envelope: CategoryEnvelopeEntity,
        cycleStartEpochDay: Long,
        cycleEndEpochDay: Long,
        cycleLabel: String,
        spentInCycle: Double
    ): EnvelopeCycleSnapshotEntity {
        val closing = computeClosingCarryover(envelope, spentInCycle)
        return EnvelopeCycleSnapshotEntity(
            envelopeId = envelope.id,
            cycleStartEpochDay = cycleStartEpochDay,
            cycleEndEpochDay = cycleEndEpochDay,
            cycleLabel = cycleLabel,
            openingCarryover = round2(envelope.currentBalanceCarryover),
            allocatedCap = round2(envelope.monthlyCap),
            spentAmount = round2(spentInCycle),
            closingCarryover = closing
        )
    }

    private fun round2(v: Double): Double = round(v * 100.0) / 100.0
}
