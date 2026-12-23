package com.expenseless.app.domain

import com.expenseless.app.data.SubscriptionEntity
import com.expenseless.app.data.TransactionWithDetails
import kotlin.math.abs
import kotlin.math.roundToLong

data class DetectedRecurringBill(
    val merchant: String,
    val suggestedAmount: Double,
    val suggestedBillingDay: Int,
    val billingPeriod: String, // "MONTHLY" or "YEARLY"
    val occurrenceCount: Int,
    val cardId: String?,
    val categoryId: String?
)

data class DetectedPriceHike(
    val merchant: String,
    val previousAverageAmount: Double,
    val latestAmount: Double,
    val increasePercent: Double,
    val annualImpactEur: Double,
    val linkedSubscriptionId: String? = null
)

data class RecurringDetectionReport(
    val untrackedBills: List<DetectedRecurringBill> = emptyList(),
    val priceHikes: List<DetectedPriceHike> = emptyList()
) {
    val hasFindings: Boolean get() = untrackedBills.isNotEmpty() || priceHikes.isNotEmpty()
}

/**
 * Pure Kotlin detector scanning historical transactions for:
 * 1. Untracked monthly/yearly recurring bills not yet registered in `subscriptions`.
 * 2. Silent price hikes (`>= 5%` AND `>= 1.00 €` increase vs. prior average).
 * Zero `android.*` imports.
 */
object RecurringBillDetector {

    fun detect(
        transactions: List<TransactionWithDetails>,
        existingSubscriptions: List<SubscriptionEntity>
    ): RecurringDetectionReport {
        val activeSubs = existingSubscriptions.filter { it.status == "ACTIVE" }
        val normalizedSubTitles = activeSubs.map { normalize(it.title) }

        val grouped = transactions
            .filter {
                val tx = it.transaction
                tx.amount > 0.0 &&
                    !tx.isNdf &&
                    !tx.isInstallment &&
                    tx.installmentPlanId == null &&
                    tx.place.isNotBlank()
            }
            .groupBy { normalize(it.transaction.place) }
            .filter { (key, list) -> key.length >= 2 && list.size >= 2 }

        val untracked = mutableListOf<DetectedRecurringBill>()
        val hikes = mutableListOf<DetectedPriceHike>()

        for ((normName, items) in grouped) {
            val sorted = items.sortedBy { it.transaction.dateEpochDay }
            val latest = sorted.last().transaction
            val prior = sorted.dropLast(1)
            val priorAvg = prior.map { it.transaction.amount }.average()

            // Intervals in days between consecutive charges
            val intervals = sorted.zipWithNext { a, b ->
                b.transaction.dateEpochDay - a.transaction.dateEpochDay
            }.filter { it > 0L }.sorted()
            if (intervals.isEmpty()) continue
            val medianInterval = intervals[intervals.size / 2]

            val period = when (medianInterval) {
                in 25L..36L -> "MONTHLY"
                in 340L..390L -> "YEARLY"
                else -> null
            } ?: continue

            val matchedSub = activeSubs.firstOrNull {
                val subNorm = normalize(it.title)
                subNorm == normName || normName.contains(subNorm) || subNorm.contains(normName)
            }
            val alreadyTracked = matchedSub != null || normalizedSubTitles.any {
                it.isNotEmpty() && (normName == it || normName.contains(it))
            }

            // Detect silent price hikes (>= 5% and >= 1.00 €)
            val diff = latest.amount - priorAvg
            val pctIncrease = if (priorAvg > 0.0) (diff / priorAvg) * 100.0 else 0.0
            if (diff >= 1.0 && pctIncrease >= 5.0) {
                val annualMultiplier = if (period == "MONTHLY") 12.0 else 1.0
                hikes.add(
                    DetectedPriceHike(
                        merchant = latest.place.trim(),
                        previousAverageAmount = round2(priorAvg),
                        latestAmount = round2(latest.amount),
                        increasePercent = round2(pctIncrease),
                        annualImpactEur = round2(diff * annualMultiplier),
                        linkedSubscriptionId = matchedSub?.id
                    )
                )
            }

            // Detect untracked recurring bills (amounts within ±25% of average)
            if (!alreadyTracked) {
                val avgAll = sorted.map { it.transaction.amount }.average()
                val stable = sorted.all { abs(it.transaction.amount - avgAll) <= maxOf(1.5, avgAll * 0.25) }
                if (stable) {
                    val lastDate = java.time.LocalDate.ofEpochDay(latest.dateEpochDay)
                    untracked.add(
                        DetectedRecurringBill(
                            merchant = latest.place.trim(),
                            suggestedAmount = round2(latest.amount),
                            suggestedBillingDay = lastDate.dayOfMonth.coerceIn(1, 28),
                            billingPeriod = period,
                            occurrenceCount = sorted.size,
                            cardId = latest.cardId,
                            categoryId = latest.categoryId
                        )
                    )
                }
            }
        }

        return RecurringDetectionReport(
            untrackedBills = untracked.sortedByDescending { it.suggestedAmount },
            priceHikes = hikes.sortedByDescending { it.annualImpactEur }
        )
    }

    private fun normalize(value: String): String =
        value.lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
