package com.expenseless.app.domain

import com.expenseless.app.data.SavingsGoalEntity
import kotlin.math.ceil
import kotlin.math.max

/**
 * Pure Kotlin calculator for savings goal progress, ETA, and account over-allocation checks.
 */
object SavingsGoalCalculator {

    data class GoalProgress(
        val goal: SavingsGoalEntity,
        val progressFraction: Float,
        val remainingAmount: Double,
        val projectedMonthsToGoal: Int?
    )

    fun computeProgress(goal: SavingsGoalEntity): GoalProgress {
        val target = goal.targetAmount.coerceAtLeast(0.01)
        val fraction = (goal.currentAmount / target).coerceIn(0.0, 1.0).toFloat()
        val remaining = max(0.0, goal.targetAmount - goal.currentAmount)
        val monthly = goal.monthlyContributionTarget?.takeIf { it > 0.0 }
        val etaMonths = if (remaining <= 0.0) {
            0
        } else if (monthly != null) {
            ceil(remaining / monthly).toInt()
        } else {
            null
        }
        return GoalProgress(
            goal = goal,
            progressFraction = fraction,
            remainingAmount = remaining,
            projectedMonthsToGoal = etaMonths
        )
    }

    /**
     * Returns account IDs where earmarked savings goals exceed the linked account balance.
     */
    fun findOverAllocatedAccounts(
        goals: List<SavingsGoalEntity>,
        accountBalances: Map<String, Double>
    ): Set<String> {
        val allocatedByAccount = goals
            .filter { !it.isArchived && !it.linkedAccountId.isNullOrBlank() }
            .groupBy { it.linkedAccountId!! }
            .mapValues { (_, list) -> list.sumOf { it.currentAmount } }

        return allocatedByAccount
            .filter { (accountId, allocated) ->
                val balance = accountBalances[accountId] ?: 0.0
                allocated > balance + 0.01
            }
            .keys
    }
}
