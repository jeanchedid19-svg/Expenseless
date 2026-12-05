package com.expenseless.app.domain

import com.expenseless.app.data.TransactionWithDetails
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

enum class DailyLimitVerdict {
    ZERO_SPEND,
    UNDER_LIMIT,
    OVER_LIMIT
}

data class DailySummaryTransactionItem(
    val id: String,
    val place: String,
    val amount: Double,
    val cardName: String,
    val categoryName: String,
    val isFixedBill: Boolean
)

data class DailySummaryReport(
    val date: LocalDate,
    val cycleLabel: String,
    val currencySymbol: String,
    val excludeFixedBillsFromLimit: Boolean,
    val todayTransactions: List<DailySummaryTransactionItem>,
    val todayTotalSpend: Double,
    val todayDayToDaySpend: Double,
    val todayEvaluatedSpend: Double,
    val cycleSpentBeforeToday: Double,
    val cycleSpentAfterToday: Double,
    val remainingBudgetBeforeToday: Double,
    val remainingBudgetAfterToday: Double,
    val remainingDaysIncludingToday: Int,
    val remainingDaysAfterToday: Int,
    val dailyLimitBeforeToday: Double,
    val updatedDailyLimit: Double,
    val dailyLimitDelta: Double,
    val limitDifferenceAmount: Double,
    val verdict: DailyLimitVerdict,
    val statusNote: String
)

object DailySummaryCalculator {

    fun formatMoney(amount: Double, currencySymbol: String): String {
        return String.format(Locale.US, "%.2f %s", amount, currencySymbol)
    }

    fun compute(
        today: LocalDate,
        cycleWindow: BillingCycleWindow,
        monthlyBudget: Double,
        cycleTransactions: List<TransactionWithDetails>,
        currencySymbol: String = "€",
        excludeFixedBillsFromLimit: Boolean = true
    ): DailySummaryReport {
        val confirmedInCycle = cycleTransactions.filter {
            it.transaction.transactionStatus != "SCHEDULED"
        }

        val todayItems = confirmedInCycle
            .filter { it.transaction.localDate == today }
            .sortedByDescending { abs(it.transaction.amount) }
            .map { detail ->
                val tx = detail.transaction
                val isFixed = DashboardAnalytics.isFixedCategory(
                    categoryName = detail.category?.name,
                    categoryId = detail.category?.id,
                    hasFixedLink = tx.loanId != null || tx.subscriptionId != null
                )
                DailySummaryTransactionItem(
                    id = tx.id,
                    place = tx.place.ifBlank { "Expense" },
                    amount = tx.amount,
                    cardName = detail.card?.name ?: "Card",
                    categoryName = detail.category?.name ?: "Other",
                    isFixedBill = isFixed
                )
            }

        val todayTotalSpend = todayItems.sumOf { it.amount }
        val todayDayToDaySpend = todayItems.filter { !it.isFixedBill }.sumOf { it.amount }
        val todayEvaluatedSpend = if (excludeFixedBillsFromLimit) {
            todayDayToDaySpend
        } else {
            todayTotalSpend
        }

        val cycleSpentBeforeToday = confirmedInCycle
            .filter { it.transaction.localDate.isBefore(today) }
            .sumOf { it.transaction.amount }

        val cycleSpentAfterToday = confirmedInCycle
            .filter { !it.transaction.localDate.isAfter(today) }
            .sumOf { it.transaction.amount }

        val remainingBudgetBeforeToday = monthlyBudget - cycleSpentBeforeToday
        val remainingBudgetAfterToday = monthlyBudget - cycleSpentAfterToday

        val remainingDaysIncludingToday = when {
            today.isAfter(cycleWindow.endDate) -> 1
            today.isBefore(cycleWindow.startDate) -> cycleWindow.totalDays.coerceAtLeast(1)
            else -> (ChronoUnit.DAYS.between(today, cycleWindow.endDate).toInt() + 1).coerceAtLeast(1)
        }
        val remainingDaysAfterToday = when {
            !today.isBefore(cycleWindow.endDate) -> 0
            today.isBefore(cycleWindow.startDate) -> cycleWindow.totalDays.coerceAtLeast(1)
            else -> ChronoUnit.DAYS.between(today, cycleWindow.endDate).toInt().coerceAtLeast(0)
        }

        val dailyLimitBeforeToday = (remainingBudgetBeforeToday / remainingDaysIncludingToday)
            .coerceAtLeast(0.0)
        val updatedDailyLimit = if (remainingDaysAfterToday > 0) {
            (remainingBudgetAfterToday / remainingDaysAfterToday).coerceAtLeast(0.0)
        } else {
            remainingBudgetAfterToday.coerceAtLeast(0.0)
        }
        val dailyLimitDelta = updatedDailyLimit - dailyLimitBeforeToday

        val verdict: DailyLimitVerdict
        val limitDifferenceAmount: Double
        val statusNote: String

        when {
            todayItems.isEmpty() -> {
                verdict = DailyLimitVerdict.ZERO_SPEND
                limitDifferenceAmount = dailyLimitBeforeToday
                statusNote = "🎉 Zero-spend day! Your safe daily limit increased."
            }

            todayEvaluatedSpend > dailyLimitBeforeToday + 0.005 -> {
                verdict = DailyLimitVerdict.OVER_LIMIT
                limitDifferenceAmount = todayEvaluatedSpend - dailyLimitBeforeToday
                statusNote = "⚠️ Passed today's ${formatMoney(dailyLimitBeforeToday, currencySymbol)} limit by ${formatMoney(limitDifferenceAmount, currencySymbol)}"
            }

            else -> {
                verdict = DailyLimitVerdict.UNDER_LIMIT
                limitDifferenceAmount = (dailyLimitBeforeToday - todayEvaluatedSpend).coerceAtLeast(0.0)
                statusNote = "✅ Under today's ${formatMoney(dailyLimitBeforeToday, currencySymbol)} limit by ${formatMoney(limitDifferenceAmount, currencySymbol)}"
            }
        }

        return DailySummaryReport(
            date = today,
            cycleLabel = cycleWindow.label,
            currencySymbol = currencySymbol,
            excludeFixedBillsFromLimit = excludeFixedBillsFromLimit,
            todayTransactions = todayItems,
            todayTotalSpend = todayTotalSpend,
            todayDayToDaySpend = todayDayToDaySpend,
            todayEvaluatedSpend = todayEvaluatedSpend,
            cycleSpentBeforeToday = cycleSpentBeforeToday,
            cycleSpentAfterToday = cycleSpentAfterToday,
            remainingBudgetBeforeToday = remainingBudgetBeforeToday,
            remainingBudgetAfterToday = remainingBudgetAfterToday,
            remainingDaysIncludingToday = remainingDaysIncludingToday,
            remainingDaysAfterToday = remainingDaysAfterToday,
            dailyLimitBeforeToday = dailyLimitBeforeToday,
            updatedDailyLimit = updatedDailyLimit,
            dailyLimitDelta = dailyLimitDelta,
            limitDifferenceAmount = limitDifferenceAmount,
            verdict = verdict,
            statusNote = statusNote
        )
    }
}
