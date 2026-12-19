package com.expenseless.app.domain

import kotlin.math.max
import kotlin.math.round

enum class BurnPaceStatus {
    ON_PACE,
    CAUTION,
    OVERSPEND
}

data class BurnTrajectoryPoint(
    val epochDay: Long,
    val idealCumulative: Double,
    val actualCumulative: Double?,
    val projectedCumulative: Double?
)

data class BurnTrajectoryResult(
    val points: List<BurnTrajectoryPoint>,
    val projectedEndOfCycleSpend: Double,
    val projectedVariance: Double,
    val projectedZeroDayEpochDay: Long?,
    val status: BurnPaceStatus
)

data class WhatIfImpactResult(
    val hypotheticalAmount: Double,
    val previousDailyAllowance: Double,
    val newDailyAllowance: Double,
    val dailyAllowanceDelta: Double,
    val newProjectedEndOfCycleSpend: Double,
    val newProjectedVariance: Double,
    val envelopeRemainingBefore: Double?,
    val envelopeRemainingAfter: Double?,
    val breachesEnvelope: Boolean,
    val suggestedInstallment3x: Double
)

/**
 * Pure Kotlin burn-trajectory & stateless What-If simulator (v3.1.0).
 */
object BurnTrajectoryCalculator {

    fun computeTrajectory(
        cycleStartEpochDay: Long,
        cycleEndEpochDay: Long,
        todayEpochDay: Long,
        monthlyBudget: Double,
        dailyActualSpend: Map<Long, Double>,
        scheduledFutureCommitments: Map<Long, Double> = emptyMap(),
        rollingDiscretionaryDailyAvg: Double? = null
    ): BurnTrajectoryResult {
        val totalDays = max(1L, cycleEndEpochDay - cycleStartEpochDay + 1L)
        val clampedToday = todayEpochDay.coerceIn(cycleStartEpochDay, cycleEndEpochDay)
        val elapsedDays = max(1L, clampedToday - cycleStartEpochDay + 1L)

        var runningActual = 0.0
        for (day in cycleStartEpochDay..clampedToday) {
            runningActual += dailyActualSpend[day] ?: 0.0
        }
        val effectiveDailyAvg = rollingDiscretionaryDailyAvg ?: (runningActual / elapsedDays.toDouble())

        var actualCursor = 0.0
        var projectedCursor = runningActual
        var zeroDay: Long? = null
        val points = mutableListOf<BurnTrajectoryPoint>()

        for (day in cycleStartEpochDay..cycleEndEpochDay) {
            val dayIndex = (day - cycleStartEpochDay + 1L).toDouble()
            val ideal = round2(monthlyBudget * (dayIndex / totalDays.toDouble()))

            val actual = if (day <= clampedToday) {
                actualCursor += dailyActualSpend[day] ?: 0.0
                round2(actualCursor)
            } else {
                null
            }

            val projected = if (day >= clampedToday) {
                if (day > clampedToday) {
                    projectedCursor += effectiveDailyAvg + (scheduledFutureCommitments[day] ?: 0.0)
                }
                val rounded = round2(projectedCursor)
                if (zeroDay == null && monthlyBudget > 0.0 && rounded > monthlyBudget) {
                    zeroDay = day
                }
                rounded
            } else {
                null
            }

            points += BurnTrajectoryPoint(
                epochDay = day,
                idealCumulative = ideal,
                actualCumulative = actual,
                projectedCumulative = projected
            )
        }

        val endProjected = round2(projectedCursor)
        val variance = round2(monthlyBudget - endProjected)
        val status = when {
            endProjected > monthlyBudget * 1.02 -> BurnPaceStatus.OVERSPEND
            endProjected > monthlyBudget * 0.90 -> BurnPaceStatus.CAUTION
            else -> BurnPaceStatus.ON_PACE
        }

        return BurnTrajectoryResult(
            points = points,
            projectedEndOfCycleSpend = endProjected,
            projectedVariance = variance,
            projectedZeroDayEpochDay = zeroDay,
            status = status
        )
    }

    fun simulateWhatIf(
        monthlyBudget: Double,
        currentNetSpend: Double,
        daysRemaining: Int,
        baseTrajectory: BurnTrajectoryResult,
        hypotheticalAmount: Double,
        activeEnvelope: EnvelopeStatus? = null
    ): WhatIfImpactResult {
        val safeDays = max(1, daysRemaining).toDouble()
        val prevAllowance = round2((monthlyBudget - currentNetSpend) / safeDays)
        val newAllowance = round2((monthlyBudget - (currentNetSpend + hypotheticalAmount)) / safeDays)
        val newEndSpend = round2(baseTrajectory.projectedEndOfCycleSpend + hypotheticalAmount)
        val newVariance = round2(monthlyBudget - newEndSpend)
        val envBefore = activeEnvelope?.remaining
        val envAfter = envBefore?.let { round2(it - hypotheticalAmount) }

        return WhatIfImpactResult(
            hypotheticalAmount = round2(hypotheticalAmount),
            previousDailyAllowance = prevAllowance,
            newDailyAllowance = newAllowance,
            dailyAllowanceDelta = round2(newAllowance - prevAllowance),
            newProjectedEndOfCycleSpend = newEndSpend,
            newProjectedVariance = newVariance,
            envelopeRemainingBefore = envBefore,
            envelopeRemainingAfter = envAfter,
            breachesEnvelope = envAfter != null && envAfter < 0.0,
            suggestedInstallment3x = round2(hypotheticalAmount / 3.0)
        )
    }

    private fun round2(v: Double): Double = round(v * 100.0) / 100.0
}
