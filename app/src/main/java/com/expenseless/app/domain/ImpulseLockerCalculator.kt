package com.expenseless.app.domain

import com.expenseless.app.data.ImpulseItemEntity
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.round

data class ImpulseItemStatus(
    val item: ImpulseItemEntity,
    val effectiveStatus: String,
    val daysRemaining: Int,
    val progressFraction: Float,
    val opportunityCost10YrEur: Double
)

data class ImpulseLockerSummary(
    val items: List<ImpulseItemStatus>,
    val totalResistedAllTime: Double,
    val resistedCount: Int,
    val purchasedCount: Int,
    val resistRatePercent: Double,
    val activeCoolingTotal: Double
)

/**
 * Pure Kotlin calculator for the Impulse Cooling-Off Locker (v3.1.0).
 */
object ImpulseLockerCalculator {

    private const val DEFAULT_ANNUAL_RETURN = 0.07

    fun evaluateItem(
        item: ImpulseItemEntity,
        todayEpochDay: Long,
        annualReturnRate: Double = DEFAULT_ANNUAL_RETURN
    ): ImpulseItemStatus {
        val totalWindow = max(1L, item.unlockAtEpochDay - item.addedAtEpochDay)
        val elapsed = (todayEpochDay - item.addedAtEpochDay).coerceIn(0L, totalWindow)
        val daysRemaining = (item.unlockAtEpochDay - todayEpochDay).coerceAtLeast(0L).toInt()
        val effectiveStatus = if (item.status == "COOLING" && todayEpochDay >= item.unlockAtEpochDay) {
            "READY"
        } else {
            item.status
        }
        val opportunityCost = round2(item.estimatedAmount * (1.0 + annualReturnRate).pow(10.0))
        return ImpulseItemStatus(
            item = item,
            effectiveStatus = effectiveStatus,
            daysRemaining = daysRemaining,
            progressFraction = (elapsed.toFloat() / totalWindow.toFloat()).coerceIn(0f, 1f),
            opportunityCost10YrEur = opportunityCost
        )
    }

    fun summarize(
        items: List<ImpulseItemEntity>,
        todayEpochDay: Long,
        annualReturnRate: Double = DEFAULT_ANNUAL_RETURN
    ): ImpulseLockerSummary {
        val evaluated = items.map { evaluateItem(it, todayEpochDay, annualReturnRate) }
        val resisted = evaluated.filter { it.item.status == "RESISTED" }
        val purchased = evaluated.filter { it.item.status == "PURCHASED" }
        val active = evaluated.filter { it.effectiveStatus == "COOLING" || it.effectiveStatus == "READY" }
        val resolvedCount = resisted.size + purchased.size
        val resistRate = if (resolvedCount > 0) {
            round2((resisted.size.toDouble() / resolvedCount.toDouble()) * 100.0)
        } else {
            0.0
        }
        return ImpulseLockerSummary(
            items = evaluated,
            totalResistedAllTime = round2(resisted.sumOf { it.item.estimatedAmount }),
            resistedCount = resisted.size,
            purchasedCount = purchased.size,
            resistRatePercent = resistRate,
            activeCoolingTotal = round2(active.sumOf { it.item.estimatedAmount })
        )
    }

    private fun round2(v: Double): Double = round(v * 100.0) / 100.0
}
