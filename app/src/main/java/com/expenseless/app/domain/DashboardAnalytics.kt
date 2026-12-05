package com.expenseless.app.domain

import com.expenseless.app.data.TransactionWithDetails
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

data class DailySpendPoint(
    val date: LocalDate,
    val label: String,
    val amount: Double,
    val heightFraction: Float,
    val isFuture: Boolean,
    val topNote: String = ""
)

data class CategoryBreakdown(
    val categoryId: String,
    val categoryName: String,
    val amount: Double,
    val percentage: Float,
    val transactionCount: Int,
    val averageTicket: Double = if (transactionCount > 0) amount / transactionCount else 0.0,
    val isFixed: Boolean = false
)

data class CardBreakdown(
    val cardId: String,
    val cardName: String,
    val netAmount: Double,
    val percentage: Float,
    val transactionCount: Int
)

data class DashboardSummary(
    val cycleWindow: BillingCycleWindow,
    val monthlyBudget: Double,
    val netSpend: Double,
    val scheduledInstallmentsSpend: Double = 0.0,
    val projectedCycleSpend: Double = 0.0,
    val remainingBudget: Double,
    val budgetProgress: Float,
    val cycleProgress: Float = 0f,
    val dailyBurnRate: Double,
    val recommendedDailyAllowance: Double,
    val totalTransactionCount: Int = 0,
    val dayToDayTransactionCount: Int = 0,
    val overallAverageTicket: Double = 0.0,
    val dayToDayAverageTicket: Double = 0.0,
    val topMerchantName: String = "—",
    val topMerchantVisits: Int = 0,
    val dailyRhythm: List<DailySpendPoint> = emptyList(),
    val categoryBreakdowns: List<CategoryBreakdown>,
    val cardBreakdowns: List<CardBreakdown>
)

object DashboardAnalytics {

    private val fixedKeywords = listOf(
        "loan",
        "rent",
        "loyer",
        "insur",
        "home expense",
        "housing",
        "subscription",
        "cat_housing",
        "cat_subscriptions"
    )

    fun isFixedCategory(
        categoryName: String?,
        categoryId: String?,
        hasFixedLink: Boolean = false
    ): Boolean {
        if (hasFixedLink) return true
        val combined = "${categoryName.orEmpty()} ${categoryId.orEmpty()}".lowercase(Locale.ROOT)
        return fixedKeywords.any { combined.contains(it) }
    }

    fun computeSummary(
        cycleWindow: BillingCycleWindow,
        monthlyBudget: Double,
        cycleTransactions: List<TransactionWithDetails>
    ): DashboardSummary {
        // Confirmed transactions count toward actual net spend (negative NDF offsets positive spend)
        val confirmedTransactions = cycleTransactions.filter {
            it.transaction.transactionStatus != "SCHEDULED"
        }
        val scheduledInstallmentsSpend = cycleTransactions
            .filter { it.transaction.transactionStatus == "SCHEDULED" && it.transaction.amount > 0.0 }
            .sumOf { it.transaction.amount }

        val netSpend = confirmedTransactions.sumOf { it.transaction.amount }
        val projectedCycleSpend = netSpend + scheduledInstallmentsSpend

        val remainingBudget = monthlyBudget - netSpend
        val budgetProgress = if (monthlyBudget > 0) {
            (netSpend.coerceAtLeast(0.0) / monthlyBudget).toFloat().coerceIn(0f, 1.5f)
        } else {
            0f
        }
        val cycleProgress = (cycleWindow.daysElapsed.toFloat() / cycleWindow.totalDays.coerceAtLeast(1).toFloat())
            .coerceIn(0f, 1f)

        val elapsedForRate = cycleWindow.daysElapsed.coerceAtLeast(1)
        val dailyBurnRate = netSpend.coerceAtLeast(0.0) / elapsedForRate
        val remainingDaysForAllowance = cycleWindow.daysRemaining.coerceAtLeast(1)
        val recommendedDailyAllowance = (remainingBudget / remainingDaysForAllowance).coerceAtLeast(0.0)

        // Category breakdown (confirmed transactions, grouped by category)
        val categoryTotals = confirmedTransactions
            .groupBy { it.category?.id ?: "uncategorized" }
            .map { (catId, items) ->
                val cat = items.first().category
                val sum = items.sumOf { it.transaction.amount }
                val hasFixedLink = items.any {
                    it.transaction.loanId != null || it.transaction.subscriptionId != null
                }
                val isFixed = isFixedCategory(cat?.name, catId, hasFixedLink)
                Triple(catId, cat?.name ?: "Other", Triple(sum, items.size, isFixed))
            }

        val totalPositiveCategorySpend = categoryTotals
            .map { it.third.first }
            .filter { it > 0.0 }
            .sum()
            .coerceAtLeast(0.01)

        val categoryBreakdowns = categoryTotals
            .map { (catId, catName, triple) ->
                val (sum, count, isFixed) = triple
                val pct = if (sum > 0) {
                    ((sum / totalPositiveCategorySpend) * 100.0).toFloat()
                } else {
                    0f
                }
                val avgTicket = if (count > 0) abs(sum) / count else 0.0
                CategoryBreakdown(
                    categoryId = catId,
                    categoryName = catName,
                    amount = sum,
                    percentage = pct,
                    transactionCount = count,
                    averageTicket = avgTicket,
                    isFixed = isFixed
                )
            }
            .sortedByDescending { abs(it.amount) }

        // Card breakdown (confirmed transactions, grouped by card)
        val cardTotals = confirmedTransactions
            .groupBy { it.card?.id ?: "other_card" }
            .map { (cardId, items) ->
                val card = items.first().card
                val sum = items.sumOf { it.transaction.amount }
                Triple(cardId, card?.name ?: "Other Card", Pair(sum, items.size))
            }

        val totalPositiveCardSpend = cardTotals
            .map { it.third.first }
            .filter { it > 0.0 }
            .sum()
            .coerceAtLeast(0.01)

        val cardBreakdowns = cardTotals
            .map { (cardId, cardName, sumAndCount) ->
                val (sum, count) = sumAndCount
                val pct = if (sum > 0) {
                    ((sum / totalPositiveCardSpend) * 100.0).toFloat()
                } else {
                    0f
                }
                CardBreakdown(
                    cardId = cardId,
                    cardName = cardName,
                    netAmount = sum,
                    percentage = pct,
                    transactionCount = count
                )
            }
            .sortedByDescending { abs(it.netAmount) }

        // 3-Pill KPI Strip metrics (derived from positive confirmed transactions)
        val positiveConfirmed = confirmedTransactions.filter { it.transaction.amount > 0.0 }
        val dayToDayConfirmed = positiveConfirmed.filter {
            !isFixedCategory(
                it.category?.name,
                it.category?.id,
                it.transaction.loanId != null || it.transaction.subscriptionId != null
            )
        }
        val totalTransactionCount = positiveConfirmed.size
        val dayToDayTransactionCount = dayToDayConfirmed.size
        val overallAverageTicket = if (totalTransactionCount > 0) {
            positiveConfirmed.sumOf { it.transaction.amount } / totalTransactionCount
        } else {
            0.0
        }
        val dayToDayAverageTicket = if (dayToDayTransactionCount > 0) {
            dayToDayConfirmed.sumOf { it.transaction.amount } / dayToDayTransactionCount
        } else {
            0.0
        }

        val merchantGroups = positiveConfirmed
            .filter { it.transaction.place.isNotBlank() }
            .groupBy { it.transaction.place.trim() }
        val maxVisits = merchantGroups.values.maxOfOrNull { it.size } ?: 0
        val topMerchantName = if (maxVisits > 0) {
            merchantGroups.entries
                .filter { it.value.size == maxVisits }
                .sortedByDescending { entry -> entry.value.sumOf { it.transaction.amount } }
                .take(2)
                .joinToString(" & ") { it.key }
        } else {
            "—"
        }

        // Daily spending rhythm across every day in the billing cycle
        val dayLabelFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
        val byDate = positiveConfirmed.groupBy { it.transaction.localDate }
        val rawDays = (0 until cycleWindow.totalDays.coerceAtLeast(1)).map { dayIdx ->
            val date = cycleWindow.startDate.plusDays(dayIdx.toLong())
            val isFuture = dayIdx >= cycleWindow.daysElapsed
            val dayItems = byDate[date].orEmpty()
            val dayAmount = dayItems.sumOf { it.transaction.amount }
            val topNote = dayItems.maxByOrNull { it.transaction.amount }?.transaction?.place
                ?: if (isFuture) "Upcoming" else "Quiet day"
            Triple(date, isFuture, Pair(dayAmount, topNote))
        }
        val maxDailyAmount = rawDays.maxOfOrNull { it.third.first }?.coerceAtLeast(1.0) ?: 1.0
        val dailyRhythm = rawDays.map { (date, isFuture, amountAndNote) ->
            val (dayAmount, topNote) = amountAndNote
            val heightFraction = (dayAmount / maxDailyAmount).toFloat().coerceIn(0f, 1f)
            DailySpendPoint(
                date = date,
                label = date.format(dayLabelFormatter),
                amount = dayAmount,
                heightFraction = heightFraction,
                isFuture = isFuture,
                topNote = topNote
            )
        }

        return DashboardSummary(
            cycleWindow = cycleWindow,
            monthlyBudget = monthlyBudget,
            netSpend = netSpend,
            scheduledInstallmentsSpend = scheduledInstallmentsSpend,
            projectedCycleSpend = projectedCycleSpend,
            remainingBudget = remainingBudget,
            budgetProgress = budgetProgress,
            cycleProgress = cycleProgress,
            dailyBurnRate = dailyBurnRate,
            recommendedDailyAllowance = recommendedDailyAllowance,
            totalTransactionCount = totalTransactionCount,
            dayToDayTransactionCount = dayToDayTransactionCount,
            overallAverageTicket = overallAverageTicket,
            dayToDayAverageTicket = dayToDayAverageTicket,
            topMerchantName = topMerchantName,
            topMerchantVisits = maxVisits,
            dailyRhythm = dailyRhythm,
            categoryBreakdowns = categoryBreakdowns,
            cardBreakdowns = cardBreakdowns
        )
    }
}
