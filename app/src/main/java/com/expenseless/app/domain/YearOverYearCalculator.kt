package com.expenseless.app.domain

/**
 * Pure Kotlin Year-over-Year comparison calculator.
 * Zero `android.*` imports.
 */
object YearOverYearCalculator {

    data class YoYComparison(
        val currentYear: Int,
        val previousYear: Int,
        val spendDelta: Double,
        val incomeDelta: Double,
        val savingsDelta: Double,
        val spendChangePercent: Double?
    )

    fun compare(
        current: AnnualTaxPackBuilder.AnnualSummary,
        previous: AnnualTaxPackBuilder.AnnualSummary
    ): YoYComparison {
        val spendDelta = current.totalSpend - previous.totalSpend
        val spendPct = if (previous.totalSpend > 0.0) {
            (spendDelta / previous.totalSpend) * 100.0
        } else {
            null
        }
        return YoYComparison(
            currentYear = current.year,
            previousYear = previous.year,
            spendDelta = spendDelta,
            incomeDelta = current.totalIncome - previous.totalIncome,
            savingsDelta = current.netSavings - previous.netSavings,
            spendChangePercent = spendPct
        )
    }
}
