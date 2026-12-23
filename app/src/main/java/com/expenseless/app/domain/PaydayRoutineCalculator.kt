package com.expenseless.app.domain

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.CategoryEnvelopeEntity
import com.expenseless.app.data.SavingsGoalEntity
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToLong

enum class PaydayStepKind {
    SETTLE_DEFERRED_CARDS,
    LIVRET_QUINZAINE_CHECK,
    FUND_SAVINGS_GOALS,
    REVIEW_ENVELOPES,
    DEPLOY_SURPLUS_DCA
}

data class PaydayRoutineStep(
    val kind: PaydayStepKind,
    val title: String,
    val subtitle: String,
    val amountEur: Double? = null,
    val isUrgent: Boolean = false
)

data class PaydayRoutinePlan(
    val steps: List<PaydayRoutineStep> = emptyList(),
    val totalPlannedAllocationEur: Double = 0.0,
    val isQuinzaineOptimalWindow: Boolean = false
)

/**
 * Pure Kotlin builder for the monthly **Payday Routine Wizard** checklist.
 * Zero `android.*` imports.
 */
object PaydayRoutineCalculator {

    fun buildPlan(
        forecastSummary: CashFlowForecastSummary,
        savingsGoals: List<SavingsGoalEntity>,
        envelopes: List<CategoryEnvelopeEntity>,
        accounts: List<AccountEntity>,
        surplusSummary: CashFlowSurplusSummary,
        today: LocalDate = LocalDate.now()
    ): PaydayRoutinePlan {
        val steps = mutableListOf<PaydayRoutineStep>()
        var plannedTotal = 0.0

        // 1. Deferred card statements
        val deferredTotal = forecastSummary.deferredStatements.sumOf { max(0.0, it.unsettledAmount) }
        if (deferredTotal > 0.0) {
            steps.add(
                PaydayRoutineStep(
                    kind = PaydayStepKind.SETTLE_DEFERRED_CARDS,
                    title = "Reserve Deferred Card Debits",
                    subtitle = "${forecastSummary.deferredStatements.size} deferred card statement(s) pending",
                    amountEur = round2(deferredTotal),
                    isUrgent = true
                )
            )
            plannedTotal += deferredTotal
        }

        // 2. French Livret A / LDDS quinzaine timing check (optimal right before 15th or end of month)
        val hasRegulatedSavings = accounts.any {
            it.type == "SAVINGS" ||
                it.name.contains("livret", true) ||
                it.name.contains("ldds", true)
        }
        val day = today.dayOfMonth
        val isQuinzaineWindow = day in 12..15 || day >= 27
        if (hasRegulatedSavings) {
            steps.add(
                PaydayRoutineStep(
                    kind = PaydayStepKind.LIVRET_QUINZAINE_CHECK,
                    title = if (isQuinzaineWindow) "Quinzaine Deposit Window Open" else "Schedule Livret Transfer",
                    subtitle = if (isQuinzaineWindow) {
                        "Deposit before the 15th or 1st to capture the next full quinzaine of interest."
                    } else {
                        "Best days to transfer into Livret A/LDDS: 14th or 29th of the month."
                    },
                    isUrgent = isQuinzaineWindow
                )
            )
        }

        // 3. Savings goals monthly contributions
        val activeGoals = savingsGoals.filter { !it.isArchived }
        val goalsMonthlyTarget = activeGoals.sumOf { max(0.0, it.monthlyContributionTarget ?: 0.0) }
        if (activeGoals.isNotEmpty()) {
            steps.add(
                PaydayRoutineStep(
                    kind = PaydayStepKind.FUND_SAVINGS_GOALS,
                    title = "Fund Savings Goals",
                    subtitle = "${activeGoals.size} active goal(s)",
                    amountEur = if (goalsMonthlyTarget > 0.0) round2(goalsMonthlyTarget) else null
                )
            )
            plannedTotal += goalsMonthlyTarget
        }

        // 4. Category envelopes rollover review
        val activeEnvelopes = envelopes.filter { it.isActive }
        if (activeEnvelopes.isNotEmpty()) {
            val envTotal = activeEnvelopes.sumOf { max(0.0, it.monthlyCap) }
            steps.add(
                PaydayRoutineStep(
                    kind = PaydayStepKind.REVIEW_ENVELOPES,
                    title = "Reset & Review Category Envelopes",
                    subtitle = "${activeEnvelopes.size} active envelope(s) for this cycle",
                    amountEur = round2(envTotal)
                )
            )
        }

        // 5. Free-to-invest DCA surplus
        val investable = max(0.0, surplusSummary.investableSurplus)
        if (investable > 0.0) {
            steps.add(
                PaydayRoutineStep(
                    kind = PaydayStepKind.DEPLOY_SURPLUS_DCA,
                    title = "Deploy Monthly DCA Surplus",
                    subtitle = "Estimated surplus free after bills, buffer & goals",
                    amountEur = round2(investable)
                )
            )
            plannedTotal += investable
        }

        return PaydayRoutinePlan(
            steps = steps,
            totalPlannedAllocationEur = round2(plannedTotal),
            isQuinzaineOptimalWindow = isQuinzaineWindow
        )
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
