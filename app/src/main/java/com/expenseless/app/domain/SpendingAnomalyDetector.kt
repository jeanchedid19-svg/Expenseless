package com.expenseless.app.domain

import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.TransactionEntity
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

enum class AnomalyKind {
    CASH_CRUNCH_WARNING,
    MERCHANT_SPIKE,
    CATEGORY_PACING_ALERT,
    DUPLICATE_CHARGE_SUSPECT
}

enum class AnomalySeverity {
    HIGH,
    MEDIUM
}

data class LedgerAnomalyAlert(
    val id: String,
    val kind: AnomalyKind,
    val severity: AnomalySeverity,
    val title: String,
    val message: String,
    val amountEur: Double,
    val suggestedPrompt: String,
    val targetAction: String // "ACTIVITY", "CASH_FLOW", "ASK_AI"
)

/**
 * Pure Kotlin proactive spending anomaly & cash-crunch detector.
 * Zero `android.*` imports.
 */
object SpendingAnomalyDetector {

    fun detect(
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        forecastSummary: CashFlowForecastSummary = CashFlowForecastSummary(),
        cycleStartEpochDay: Long,
        cycleEndEpochDay: Long,
        todayEpochDay: Long = LocalDate.now().toEpochDay(),
        lowBalanceWarningEur: Double = 200.0,
        dismissedIds: Set<String> = emptySet(),
        currencySymbol: String = "€"
    ): List<LedgerAnomalyAlert> {
        val alerts = mutableListOf<LedgerAnomalyAlert>()
        val catMap = categories.associateBy { it.id }

        // 1. Cash crunch warning (HIGH)
        val lowestProjected = forecastSummary.totalTrueFreeCash
        if (forecastSummary.checkingTotal > 0.0 && lowestProjected < lowBalanceWarningEur) {
            alerts += LedgerAnomalyAlert(
                id = "cash_crunch_$todayEpochDay",
                kind = AnomalyKind.CASH_CRUNCH_WARNING,
                severity = AnomalySeverity.HIGH,
                title = "Cash Crunch Alert",
                message = "Free cash after deferred debits & buffers is ${fmt(lowestProjected, currencySymbol)} (below ${fmt(lowBalanceWarningEur, currencySymbol)}).",
                amountEur = lowestProjected,
                suggestedPrompt = "How can I avoid a cash shortfall before my next paycheck?",
                targetAction = "CASH_FLOW"
            )
        }

        val confirmedExpenses = transactions.filter {
            !it.isNdf &&
                it.amount > 0.0 &&
                it.transactionStatus != "SCHEDULED" &&
                it.dateEpochDay in (todayEpochDay - 180)..todayEpochDay
        }

        // 2. Duplicate charge suspect (HIGH) — same normalized merchant, exact amount (±0.01), within ±1 day
        val recentForDup = confirmedExpenses
            .filter { it.dateEpochDay >= todayEpochDay - 30 }
            .sortedBy { it.dateEpochDay }
        val seenDupKeys = mutableSetOf<String>()
        for (i in recentForDup.indices) {
            val a = recentForDup[i]
            val normA = normalizeMerchant(a.place)
            if (normA.isEmpty()) continue
            for (j in (i + 1) until recentForDup.size) {
                val b = recentForDup[j]
                if (b.dateEpochDay - a.dateEpochDay > 1L) break
                if (abs(a.amount - b.amount) <= 0.01 && normalizeMerchant(b.place) == normA) {
                    val key = "dup_${normA}_${String.format(Locale.US, "%.2f", a.amount)}_${a.dateEpochDay}"
                    if (seenDupKeys.add(key)) {
                        alerts += LedgerAnomalyAlert(
                            id = key,
                            kind = AnomalyKind.DUPLICATE_CHARGE_SUSPECT,
                            severity = AnomalySeverity.HIGH,
                            title = "Possible Duplicate Charge",
                            message = "${a.place} billed ${fmt(a.amount, currencySymbol)} twice within ${b.dateEpochDay - a.dateEpochDay}d.",
                            amountEur = a.amount,
                            suggestedPrompt = "Check if ${a.place} charged me twice for ${fmt(a.amount, currencySymbol)}.",
                            targetAction = "ACTIVITY"
                        )
                    }
                }
            }
        }

        // 3. Merchant spike (MEDIUM) — >= 2x median of prior >= 2 occurrences and >= 15 EUR delta
        val byMerchant = confirmedExpenses
            .filter { normalizeMerchant(it.place).isNotEmpty() }
            .groupBy { normalizeMerchant(it.place) }
        for ((normName, list) in byMerchant) {
            val recent = list.filter { it.dateEpochDay >= todayEpochDay - 30 }
            val prior = list.filter { it.dateEpochDay < todayEpochDay - 30 }
            if (prior.size < 2 || recent.isEmpty()) continue
            val med = median(prior.map { it.amount })
            val spike = recent.maxByOrNull { it.amount } ?: continue
            if (med > 0.0 && spike.amount >= med * 2.0 && (spike.amount - med) >= 15.0) {
                alerts += LedgerAnomalyAlert(
                    id = "spike_${normName}_${spike.dateEpochDay}",
                    kind = AnomalyKind.MERCHANT_SPIKE,
                    severity = AnomalySeverity.MEDIUM,
                    title = "Spending Spike: ${spike.place}",
                    message = "${fmt(spike.amount, currencySymbol)} vs typical median ${fmt(med, currencySymbol)}.",
                    amountEur = spike.amount - med,
                    suggestedPrompt = "Analyze why my spend at ${spike.place} spiked to ${fmt(spike.amount, currencySymbol)}.",
                    targetAction = "ACTIVITY"
                )
            }
        }

        // 4. Category pacing alert (MEDIUM) — >= 1.4x average pace of prior cycles and >= 30 EUR delta
        val cycleLen = (cycleEndEpochDay - cycleStartEpochDay + 1).coerceAtLeast(1L)
        val elapsedDays = (todayEpochDay - cycleStartEpochDay + 1).coerceIn(1L, cycleLen)
        val currentByCat = confirmedExpenses
            .filter { it.dateEpochDay in cycleStartEpochDay..todayEpochDay && it.categoryId != null }
            .groupBy { it.categoryId!! }
        for ((catId, curList) in currentByCat) {
            val curTotal = curList.sumOf { it.amount }
            val priorTotals = (1..3).mapNotNull { offset ->
                val pStart = cycleStartEpochDay - (offset * cycleLen)
                val pElapsedEnd = pStart + elapsedDays - 1
                val sum = confirmedExpenses
                    .filter { it.categoryId == catId && it.dateEpochDay in pStart..pElapsedEnd }
                    .sumOf { it.amount }
                sum.takeIf { it > 0.0 }
            }
            if (priorTotals.isEmpty()) continue
            val avgPrior = priorTotals.average()
            if (curTotal >= avgPrior * 1.4 && (curTotal - avgPrior) >= 30.0) {
                val catName = catMap[catId]?.name ?: "Category"
                alerts += LedgerAnomalyAlert(
                    id = "pace_${catId}_$cycleStartEpochDay",
                    kind = AnomalyKind.CATEGORY_PACING_ALERT,
                    severity = AnomalySeverity.MEDIUM,
                    title = "$catName Running Hot",
                    message = "${fmt(curTotal, currencySymbol)} so far vs ${fmt(avgPrior, currencySymbol)} typical pace.",
                    amountEur = curTotal - avgPrior,
                    suggestedPrompt = "Compare my $catName spending this cycle vs previous cycles.",
                    targetAction = "ASK_AI"
                )
            }
        }

        return alerts
            .filter { it.id !in dismissedIds }
            .sortedWith(
                compareBy<LedgerAnomalyAlert> { if (it.severity == AnomalySeverity.HIGH) 0 else 1 }
                    .thenByDescending { it.amountEur }
            )
            .take(3)
    }

    private fun normalizeMerchant(raw: String): String =
        raw.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")

    private fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
    }

    private fun fmt(value: Double, symbol: String): String =
        String.format(Locale.US, "%.2f %s", value, symbol)
}
