package com.expenseless.app.domain

import java.time.LocalDate
import kotlin.math.abs

enum class DebtPayoffStrategy {
    BASELINE,
    AVALANCHE,
    SNOWBALL
}

data class DebtAccountInput(
    val id: String,
    val title: String,
    val kind: String, // "LOAN", "BNPL"
    val balance: Double,
    val aprPercent: Double,
    val minimumMonthlyPayment: Double
)

data class DebtPayoffEvent(
    val id: String,
    val title: String,
    val kind: String,
    val paidOffMonth: Int,
    val paidOffDate: LocalDate,
    val totalInterestPaid: Double
)

data class DebtStrategyResult(
    val strategy: DebtPayoffStrategy,
    val monthsToPayoff: Int,
    val debtFreeDate: LocalDate,
    val totalInterestPaid: Double,
    val totalPaid: Double,
    val cappedAtHorizon: Boolean,
    val balanceCurve: List<Double>,
    val payoffOrder: List<DebtPayoffEvent>
)

data class DebtComparisonResult(
    val baseline: DebtStrategyResult,
    val avalanche: DebtStrategyResult,
    val snowball: DebtStrategyResult,
    val extraMonthlyBudget: Double,
    val interestSavedAvalancheVsBaseline: Double,
    val interestSavedSnowballVsBaseline: Double,
    val interestSavedAvalancheVsSnowball: Double,
    val monthsSavedAvalancheVsBaseline: Int,
    val monthsSavedSnowballVsBaseline: Int,
    val recommendedStrategy: DebtPayoffStrategy
)

/**
 * Pure Kotlin Debt Snowball vs. Avalanche payoff simulator.
 * Zero `android.*` imports.
 */
object DebtPayoffSimulator {

    const val MAX_MONTHS = 600

    fun buildInputsFromLoansAndBnpl(
        loanModels: List<LoanUiModel>,
        installmentPlans: List<InstallmentPlanUiModel>
    ): List<DebtAccountInput> {
        val loans = loanModels
            .filter { it.loan.status == "ACTIVE" && (it.loan.remainingPrincipalOverride ?: it.remainingBalance) > 0.01 }
            .map { model ->
                val balance = (model.loan.remainingPrincipalOverride ?: model.remainingBalance).coerceAtLeast(0.0)
                val minPayment = (model.loan.minimumPaymentOverride ?: model.loan.monthlyInstallment).coerceAtLeast(0.0)
                DebtAccountInput(
                    id = model.loan.id,
                    title = model.loan.title,
                    kind = "LOAN",
                    balance = balance,
                    aprPercent = model.loan.annualInterestRatePercent.coerceAtLeast(0.0),
                    minimumMonthlyPayment = minPayment
                )
            }

        val bnpl = installmentPlans
            .filter { it.remainingAmount > 0.01 && it.plan.status == "ACTIVE" }
            .map { plan ->
                DebtAccountInput(
                    id = "bnpl_${plan.plan.id}",
                    title = plan.plan.title,
                    kind = "BNPL",
                    balance = plan.remainingAmount.coerceAtLeast(0.0),
                    aprPercent = 0.0,
                    minimumMonthlyPayment = plan.plan.installmentAmount.coerceAtLeast(0.0)
                )
            }

        return loans + bnpl
    }

    fun simulate(
        accounts: List<DebtAccountInput>,
        strategy: DebtPayoffStrategy,
        extraMonthlyBudget: Double = 0.0,
        startDate: LocalDate = LocalDate.now()
    ): DebtStrategyResult {
        val active = accounts.filter { it.balance > 0.01 }.map {
            MutableDebt(
                input = it,
                balance = it.balance,
                interestPaid = 0.0,
                totalPaid = 0.0
            )
        }
        if (active.isEmpty()) {
            return DebtStrategyResult(
                strategy = strategy,
                monthsToPayoff = 0,
                debtFreeDate = startDate,
                totalInterestPaid = 0.0,
                totalPaid = 0.0,
                cappedAtHorizon = false,
                balanceCurve = listOf(0.0),
                payoffOrder = emptyList()
            )
        }

        val extra = if (strategy == DebtPayoffStrategy.BASELINE) 0.0 else extraMonthlyBudget.coerceAtLeast(0.0)
        val totalMinBudget = active.sumOf { it.input.minimumMonthlyPayment.coerceAtLeast(0.0) }
        val fixedRolloverBudget = totalMinBudget + extra

        val curve = mutableListOf(active.sumOf { it.balance })
        val payoffEvents = mutableListOf<DebtPayoffEvent>()
        var month = 0

        while (month < MAX_MONTHS && active.any { it.balance > 0.01 }) {
            month++

            // 1. Accrue monthly interest
            for (debt in active) {
                if (debt.balance <= 0.01) continue
                val monthlyRate = (debt.input.aprPercent.coerceAtLeast(0.0) / 100.0) / 12.0
                if (monthlyRate > 0.0) {
                    val interest = debt.balance * monthlyRate
                    debt.balance += interest
                    debt.interestPaid += interest
                }
            }

            // 2. Pay minimum payments first
            var spentThisMonth = 0.0
            for (debt in active) {
                if (debt.balance <= 0.01) continue
                val minPay = debt.input.minimumMonthlyPayment.coerceAtLeast(0.0)
                val payment = minPay.coerceAtMost(debt.balance)
                debt.balance -= payment
                debt.totalPaid += payment
                spentThisMonth += payment
                if (debt.balance <= 0.01 && !debt.recordedPaidOff) {
                    debt.balance = 0.0
                    debt.recordedPaidOff = true
                    payoffEvents.add(
                        DebtPayoffEvent(
                            id = debt.input.id,
                            title = debt.input.title,
                            kind = debt.input.kind,
                            paidOffMonth = month,
                            paidOffDate = startDate.plusMonths(month.toLong()),
                            totalInterestPaid = debt.interestPaid
                        )
                    )
                }
            }

            // 3. Apply rollover + extra budget (Snowball / Avalanche only)
            if (strategy != DebtPayoffStrategy.BASELINE) {
                var remainingExtra = (fixedRolloverBudget - spentThisMonth).coerceAtLeast(0.0)
                while (remainingExtra > 0.01) {
                    val target = when (strategy) {
                        DebtPayoffStrategy.AVALANCHE -> active
                            .filter { it.balance > 0.01 }
                            .minWithOrNull(
                                compareByDescending<MutableDebt> { it.input.aprPercent }
                                    .thenBy { it.balance }
                            )
                        DebtPayoffStrategy.SNOWBALL -> active
                            .filter { it.balance > 0.01 }
                            .minWithOrNull(
                                compareBy<MutableDebt> { it.balance }
                                    .thenByDescending { it.input.aprPercent }
                            )
                        DebtPayoffStrategy.BASELINE -> null
                    } ?: break

                    val payment = remainingExtra.coerceAtMost(target.balance)
                    target.balance -= payment
                    target.totalPaid += payment
                    remainingExtra -= payment
                    if (target.balance <= 0.01 && !target.recordedPaidOff) {
                        target.balance = 0.0
                        target.recordedPaidOff = true
                        payoffEvents.add(
                            DebtPayoffEvent(
                                id = target.input.id,
                                title = target.input.title,
                                kind = target.input.kind,
                                paidOffMonth = month,
                                paidOffDate = startDate.plusMonths(month.toLong()),
                                totalInterestPaid = target.interestPaid
                            )
                        )
                    }
                }
            }

            val totalRem = active.sumOf { it.balance }
            curve.add(if (totalRem <= 0.01) 0.0 else totalRem)
        }

        val capped = active.any { it.balance > 0.01 }
        return DebtStrategyResult(
            strategy = strategy,
            monthsToPayoff = month,
            debtFreeDate = startDate.plusMonths(month.toLong()),
            totalInterestPaid = active.sumOf { it.interestPaid },
            totalPaid = active.sumOf { it.totalPaid },
            cappedAtHorizon = capped,
            balanceCurve = curve,
            payoffOrder = payoffEvents
        )
    }

    fun compareStrategies(
        accounts: List<DebtAccountInput>,
        extraMonthlyBudget: Double = 0.0,
        startDate: LocalDate = LocalDate.now()
    ): DebtComparisonResult {
        val cleanExtra = extraMonthlyBudget.coerceAtLeast(0.0)
        val baseline = simulate(accounts, DebtPayoffStrategy.BASELINE, 0.0, startDate)
        val avalanche = simulate(accounts, DebtPayoffStrategy.AVALANCHE, cleanExtra, startDate)
        val snowball = simulate(accounts, DebtPayoffStrategy.SNOWBALL, cleanExtra, startDate)

        val savedAvVsBase = (baseline.totalInterestPaid - avalanche.totalInterestPaid).coerceAtLeast(0.0)
        val savedSnVsBase = (baseline.totalInterestPaid - snowball.totalInterestPaid).coerceAtLeast(0.0)
        val savedAvVsSn = (snowball.totalInterestPaid - avalanche.totalInterestPaid).coerceAtLeast(0.0)

        val recommended = when {
            savedAvVsSn > 1.0 -> DebtPayoffStrategy.AVALANCHE
            snowball.monthsToPayoff < avalanche.monthsToPayoff -> DebtPayoffStrategy.SNOWBALL
            abs(savedAvVsSn) <= 1.0 && snowball.payoffOrder.firstOrNull()?.paidOffMonth ?: Int.MAX_VALUE <=
                avalanche.payoffOrder.firstOrNull()?.paidOffMonth ?: Int.MAX_VALUE -> DebtPayoffStrategy.SNOWBALL
            else -> DebtPayoffStrategy.AVALANCHE
        }

        return DebtComparisonResult(
            baseline = baseline,
            avalanche = avalanche,
            snowball = snowball,
            extraMonthlyBudget = cleanExtra,
            interestSavedAvalancheVsBaseline = savedAvVsBase,
            interestSavedSnowballVsBaseline = savedSnVsBase,
            interestSavedAvalancheVsSnowball = savedAvVsSn,
            monthsSavedAvalancheVsBaseline = (baseline.monthsToPayoff - avalanche.monthsToPayoff).coerceAtLeast(0),
            monthsSavedSnowballVsBaseline = (baseline.monthsToPayoff - snowball.monthsToPayoff).coerceAtLeast(0),
            recommendedStrategy = recommended
        )
    }

    private class MutableDebt(
        val input: DebtAccountInput,
        var balance: Double,
        var interestPaid: Double,
        var totalPaid: Double,
        var recordedPaidOff: Boolean = false
    )
}
