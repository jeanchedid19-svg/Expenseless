package com.expenseless.app.domain

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.IncomeSourceEntity
import com.expenseless.app.data.TransactionWithDetails

data class CashFlowSurplusSummary(
    val totalMonthlyIncome: Double = 0.0,
    val activeIncomeCount: Int = 0,
    val activeSubscriptionsTotal: Double = 0.0,
    val activeLoansTotal: Double = 0.0,
    val scheduledBnplThisCycle: Double = 0.0,
    val fixedCommitmentsTotal: Double = 0.0,
    val dayToDaySpend: Double = 0.0,
    val safetyBuffer: Double = 300.0,
    val rawSurplusBeforeBuffer: Double = 0.0,
    val investableSurplus: Double = 0.0,
    val savingsRatePercent: Double = 0.0,
    val hasIncomeConfigured: Boolean = false,
    // v2.4.0 Phase 1 Wealth Extensions (all optional/defaulted for backwards compatibility)
    val voucherMonthlyIncome: Double = 0.0,
    val trueFreeCashToday: Double = 0.0,
    val unsettledDeferredCardsTotal: Double = 0.0,
    val livretATargetGap: Double = 0.0,
    val waterfallDeployableSurplus: Double = 0.0,
    val hasAccountsConfigured: Boolean = false,
    val savingsGoalsMonthlyTotal: Double = 0.0
)

object CashFlowSurplusCalculator {

    fun compute(
        incomeSources: List<IncomeSourceEntity>,
        subscriptionHubSummary: SubscriptionHubSummary,
        loanHubSummary: LoanHubSummary,
        cycleTransactions: List<TransactionWithDetails>,
        safetyBuffer: Double = 300.0,
        accounts: List<AccountEntity> = emptyList(),
        cards: List<CardEntity> = emptyList(),
        forecastSummary: CashFlowForecastSummary? = null,
        savingsGoalsMonthlyTotal: Double = 0.0
    ): CashFlowSurplusSummary {
        val voucherAccountIds = accounts
            .filter { !it.isArchived && it.type == "VOUCHER" }
            .mapTo(HashSet()) { it.id }
        val ringfencedCardIds = cards
            .filter { it.settlementMode == "RINGFENCED" || it.type == "MEAL_VOUCHER" || it.linkedAccountId in voucherAccountIds }
            .mapTo(HashSet()) { it.id }

        val activeIncomes = incomeSources.filter { it.isActive }
        val (voucherIncomes, checkingIncomes) = activeIncomes.partition { inc ->
            inc.targetAccountId in voucherAccountIds || inc.targetCardId in ringfencedCardIds
        }

        val totalMonthlyIncome = checkingIncomes.sumOf { it.monthlyAmount.coerceAtLeast(0.0) }
        val voucherMonthlyIncome = voucherIncomes.sumOf { it.monthlyAmount.coerceAtLeast(0.0) }

        val activeSubscriptionsTotal = subscriptionHubSummary.activeMonthlyCommitment.coerceAtLeast(0.0)
        val activeLoansTotal = loanHubSummary.totalMonthlyLoanPayments.coerceAtLeast(0.0)
        val scheduledBnplThisCycle = cycleTransactions
            .asSequence()
            .map { it.transaction }
            .filter {
                it.isInstallment &&
                    it.transactionStatus == "SCHEDULED" &&
                    it.amount > 0.0 &&
                    it.cardId !in ringfencedCardIds
            }
            .sumOf { it.amount }
        val fixedCommitmentsTotal = activeSubscriptionsTotal + activeLoansTotal + scheduledBnplThisCycle

        // Exclude subscription/loan-linked confirmed charges (already in fixedCommitmentsTotal), NDF, and ring-fenced vouchers.
        val dayToDaySpend = cycleTransactions
            .asSequence()
            .map { it.transaction }
            .filter {
                it.transactionStatus != "SCHEDULED" &&
                    !it.isNdf &&
                    it.subscriptionId == null &&
                    it.loanId == null &&
                    it.cardId !in ringfencedCardIds
            }
            .sumOf { it.amount }
            .coerceAtLeast(0.0)

        val safeBuffer = safetyBuffer.coerceAtLeast(0.0)
        val goalsCommitment = savingsGoalsMonthlyTotal.coerceAtLeast(0.0)
        val rawSurplus = totalMonthlyIncome - fixedCommitmentsTotal - dayToDaySpend - goalsCommitment
        val investableSurplus = (rawSurplus - safeBuffer).coerceAtLeast(0.0)
        val savingsRatePercent = if (totalMonthlyIncome > 0.0) {
            ((rawSurplus / totalMonthlyIncome) * 100.0).coerceIn(-100.0, 100.0)
        } else {
            0.0
        }

        val hasAccounts = accounts.any { !it.isArchived }
        val trueFreeCash = forecastSummary?.totalTrueFreeCash ?: 0.0
        val unsettledDeferred = forecastSummary?.totalUnsettledDeferred ?: 0.0
        val livretGap = forecastSummary?.waterfall?.livretATargetGap ?: 0.0
        val waterfallDeployable = if (hasAccounts && forecastSummary != null) {
            forecastSummary.waterfall.deployableSurplus
        } else {
            investableSurplus
        }

        return CashFlowSurplusSummary(
            totalMonthlyIncome = totalMonthlyIncome,
            activeIncomeCount = checkingIncomes.size,
            activeSubscriptionsTotal = activeSubscriptionsTotal,
            activeLoansTotal = activeLoansTotal,
            scheduledBnplThisCycle = scheduledBnplThisCycle,
            fixedCommitmentsTotal = fixedCommitmentsTotal,
            dayToDaySpend = dayToDaySpend,
            safetyBuffer = safeBuffer,
            rawSurplusBeforeBuffer = rawSurplus,
            investableSurplus = investableSurplus,
            savingsRatePercent = savingsRatePercent,
            hasIncomeConfigured = checkingIncomes.any { it.monthlyAmount > 0.0 },
            voucherMonthlyIncome = voucherMonthlyIncome,
            trueFreeCashToday = trueFreeCash,
            unsettledDeferredCardsTotal = unsettledDeferred,
            livretATargetGap = livretGap,
            waterfallDeployableSurplus = waterfallDeployable,
            hasAccountsConfigured = hasAccounts,
            savingsGoalsMonthlyTotal = goalsCommitment
        )
    }
}
