package com.expenseless.app.domain

import kotlin.math.round

data class WrappedCard(
    val title: String,
    val headline: String,
    val subtitle: String
)

/**
 * Pure Kotlin generator for Cycle Wrapped retrospective story cards.
 */
object CycleWrappedCalculator {

    fun buildCards(
        cycleLabel: String,
        monthlyBudget: Double,
        netSpend: Double,
        topCategoryName: String?,
        topCategoryAmount: Double,
        noSpendDays: Int,
        bestStreak: Int,
        resistedImpulsesEur: Double
    ): List<WrappedCard> {
        val savings = round2(monthlyBudget - netSpend)
        val savingsRate = if (monthlyBudget > 0.0) round2((savings / monthlyBudget) * 100.0) else 0.0
        val cards = mutableListOf<WrappedCard>()

        cards += WrappedCard(
            title = "Cycle Verdict",
            headline = if (savings >= 0.0) "+${savings} € under budget" else "${savings} € over budget",
            subtitle = "$cycleLabel • Savings rate: $savingsRate%"
        )
        cards += WrappedCard(
            title = "No-Spend Streak",
            headline = "$noSpendDays zero-spend days",
            subtitle = "Longest streak: $bestStreak days"
        )
        if (!topCategoryName.isNullOrBlank()) {
            cards += WrappedCard(
                title = "Top Category",
                headline = topCategoryName,
                subtitle = "Spent ${round2(topCategoryAmount)} € this cycle"
            )
        }
        if (resistedImpulsesEur > 0.0) {
            cards += WrappedCard(
                title = "Mindful Wins",
                headline = "${round2(resistedImpulsesEur)} € saved",
                subtitle = "Resisted impulses banked in your locker"
            )
        }
        return cards
    }

    private fun round2(v: Double): Double = round(v * 100.0) / 100.0
}
