package com.expenseless.app.domain

import java.util.Locale

/**
 * Pure Kotlin builder creating a compact, privacy-respecting Year-in-Review brief
 * for optional Gemini advisor commentary (zero IBANs, receipt paths, or raw merchant PII).
 */
object YearInReviewContextBuilder {

    fun buildAnonymizedMarkdown(
        current: AnnualTaxPackBuilder.AnnualSummary,
        previous: AnnualTaxPackBuilder.AnnualSummary? = null
    ): String {
        val sb = StringBuilder()
        sb.appendLine("# Year-in-Review Snapshot (${current.year})")
        sb.appendLine("- **Total Income:** ${formatEur(current.totalIncome)}")
        sb.appendLine("- **Total Spend:** ${formatEur(current.totalSpend)} (${current.transactionCount} transactions)")
        sb.appendLine("- **Net Savings:** ${formatEur(current.netSavings)} (${String.format(Locale.US, "%.1f%%", current.savingsRatePercent)})")
        sb.appendLine("- **Business Expenses (NDF):** ${formatEur(current.ndfTotal)} (${current.ndfCount} items)")
        sb.appendLine("- **Mileage Allowance:** ${String.format(Locale.US, "%.1f km", current.mileageKm)} / ${formatEur(current.mileageAmountEur)}")

        if (previous != null) {
            val yoy = YearOverYearCalculator.compare(current, previous)
            sb.appendLine()
            sb.appendLine("## Year-over-Year (${yoy.currentYear} vs ${yoy.previousYear})")
            sb.appendLine("- **Spend Δ:** ${formatSignedEur(yoy.spendDelta)}")
            sb.appendLine("- **Income Δ:** ${formatSignedEur(yoy.incomeDelta)}")
            sb.appendLine("- **Savings Δ:** ${formatSignedEur(yoy.savingsDelta)}")
        }

        if (current.topCategories.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("## Top Categories")
            current.topCategories.forEach { (name, total) ->
                sb.appendLine("- $name: ${formatEur(total)}")
            }
        }
        return sb.toString().trim()
    }

    private fun formatEur(value: Double): String = String.format(Locale.US, "%.2f EUR", value)
    private fun formatSignedEur(value: Double): String = String.format(Locale.US, "%+.2f EUR", value)
}
